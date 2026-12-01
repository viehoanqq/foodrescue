package com.foodrescue.order.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.buildingblocks.security.AuthenticatedUser;
import com.foodrescue.order.api.dto.HandoverRequest;
import com.foodrescue.order.api.dto.OrderResponse;
import com.foodrescue.order.api.dto.PickupLookupResponse;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.application.port.out.IStorePolicyPort;
import com.foodrescue.order.application.usecase.CustomerOrderUseCase;
import com.foodrescue.order.application.usecase.StorePickupUseCase;
import com.foodrescue.order.domain.exception.OrderException;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class StoreOrderAccessTest {
    private final SpringDataOrderRepository orders = mock(SpringDataOrderRepository.class);
    private final SpringDataOrderItemRepository items = mock(SpringDataOrderItemRepository.class);
    private final IInventoryPort inventory = mock(IInventoryPort.class);
    private final IOutboxPort outbox = mock(IOutboxPort.class);
    private final IStorePolicyPort storePolicy = mock(IStorePolicyPort.class);
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private final StorePickupUseCase pickupUseCase = new StorePickupUseCase(orders, items, outbox);
    private final CustomerOrderUseCase orderUseCase = new CustomerOrderUseCase(orders, items, inventory, outbox);
    private final StoreOrderController orderController = new StoreOrderController(pickupUseCase, orderUseCase, storePolicy);
    private final StorePickupController pickupController = new StorePickupController(pickupUseCase, storePolicy);

    @Test
    void storeOwnerWithNullStoreIdResolvesOwnedStoreForDetailAndPickup() {
        AuthenticatedUser owner = new AuthenticatedUser(5L, "STORE_OWNER", "Owner", null);
        when(storePolicy.findStoreIdByOwnerId(5L)).thenReturn(Optional.of(7L));
        OrderEntity order = order(100L, 7L, 99L, OrderStatus.CONFIRMED, PaymentStatus.PAID);
        when(orders.findById(100L)).thenReturn(Optional.of(order));
        when(orders.findByPickupCode("FR1234")).thenReturn(Optional.of(order));
        when(items.findByOrderId(100L)).thenReturn(List.of());

        OrderResponse detail = orderController.getStoreOrderDetail(owner, 100L);
        PickupLookupResponse lookup = pickupController.lookup(owner, "FR1234");

        assertEquals(7L, detail.storeId());
        assertEquals(99L, detail.customerId());
        assertEquals(100L, lookup.orderId());
    }

    @Test
    void orderDetailRejectsOtherStore() {
        AuthenticatedUser staff = new AuthenticatedUser(12L, "STORE_STAFF", "Staff", 8L);
        OrderEntity order = order(100L, 7L, 99L, OrderStatus.CONFIRMED, PaymentStatus.PAID);
        when(orders.findById(100L)).thenReturn(Optional.of(order));

        OrderException ex = assertThrows(OrderException.class, () -> orderController.getStoreOrderDetail(staff, 100L));
        assertEquals(403, ex.status());
    }

    @Test
    void storeOwnerCancelEmitsStoreCancelledRefundEventAndRejectsStaff() throws Exception {
        AuthenticatedUser staff = new AuthenticatedUser(12L, "STORE_STAFF", "Staff", 7L);
        OrderException staffForbidden = assertThrows(OrderException.class,
                () -> orderController.cancelStoreOrder(staff, 100L, Map.of("reason", "Hết nguyên liệu")));
        assertEquals(403, staffForbidden.status());

        AuthenticatedUser owner = new AuthenticatedUser(5L, "STORE_OWNER", "Owner", null);
        when(storePolicy.findStoreIdByOwnerId(5L)).thenReturn(Optional.of(7L));
        OrderEntity order = order(100L, 7L, 99L, OrderStatus.CONFIRMED, PaymentStatus.PAID);
        when(orders.findLockedById(100L)).thenReturn(Optional.of(order));
        when(orders.save(any(OrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(items.findByOrderId(100L)).thenReturn(List.of());

        OrderResponse cancelled = orderController.cancelStoreOrder(owner, 100L, Map.of("reason", "Cửa hàng đóng cửa đột xuất"));

        assertEquals("CANCELLED", cancelled.status());
        assertEquals("REFUND_PENDING", cancelled.paymentStatus());

        ArgumentCaptor<EventEnvelope<?>> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outbox, times(3)).append(captor.capture());
        EventEnvelope<?> refundEvent = captor.getAllValues().stream()
                .filter(e -> MessagingNames.ORDER_REFUND_REQUIRED_EVENT.equals(e.eventType()))
                .findFirst()
                .orElseThrow();
        JsonNode payload = mapper.valueToTree(refundEvent.payload());
        assertEquals("STORE_CANCELLED", payload.get("reason").asText());
    }

    @Test
    void pickupHandoverRejectsUserWithoutStoreOrOwnership() {
        AuthenticatedUser customer = new AuthenticatedUser(15L, "CUSTOMER", "User", null);
        OrderException ex = assertThrows(OrderException.class,
                () -> pickupController.handover(customer, new HandoverRequest("FR1234")));
        assertEquals(403, ex.status());
    }

    private OrderEntity order(Long id, Long storeId, Long customerId, OrderStatus status, PaymentStatus paymentStatus) {
        OrderEntity order = new OrderEntity();
        order.setId(id);
        order.setOrderCode("FR-100");
        order.setStoreId(storeId);
        order.setCustomerId(customerId);
        order.setItemCount(1);
        order.setTotalAmount(new BigDecimal("50000"));
        order.setCommissionRate(new BigDecimal("15.00"));
        order.setCommissionAmount(new BigDecimal("7500"));
        order.setStoreEarning(new BigDecimal("42500"));
        order.setPickupCode("FR1234");
        order.setPickupStart(LocalDateTime.now().minusMinutes(10));
        order.setPickupEnd(LocalDateTime.now().plusHours(1));
        order.setStatus(status);
        order.setPaymentStatus(paymentStatus);
        order.setReservationId(UUID.randomUUID());
        order.setAggregateVersion(2L);
        return order;
    }
}
