package com.foodrescue.order.application.usecase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.order.api.dto.OrderResponse;
import com.foodrescue.order.application.port.out.IBatchDirectoryPort;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.domain.exception.OrderException;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderItemEntity;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CustomerOrderUseCaseTest {
    private SpringDataOrderRepository orderRepository;
    private SpringDataOrderItemRepository orderItemRepository;
    private IInventoryPort inventoryPort;
    private IOutboxPort outboxPort;
    private IBatchDirectoryPort batchDirectory;

    private CustomerOrderUseCase useCase;

    @BeforeEach
    void setUp() {
        orderRepository = mock(SpringDataOrderRepository.class);
        orderItemRepository = mock(SpringDataOrderItemRepository.class);
        inventoryPort = mock(IInventoryPort.class);
        outboxPort = mock(IOutboxPort.class);
        batchDirectory = mock(IBatchDirectoryPort.class);

        useCase = new CustomerOrderUseCase(
                orderRepository,
                orderItemRepository,
                inventoryPort,
                outboxPort,
                batchDirectory);
    }

    @Test
    void getOrderByIdIncludesBatchDetailsWhenBatchIsNoLongerPublic() {
        OrderEntity order = new OrderEntity();
        order.setId(100L);
        order.setCustomerId(8L);
        OrderItemEntity item = new OrderItemEntity();
        item.setId(1L);
        item.setBatchId(15L);
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("40000"));
        item.setSubtotal(new BigDecimal("40000"));

        when(orderRepository.findById(100L)).thenReturn(Optional.of(order));
        when(orderItemRepository.findByOrderId(100L)).thenReturn(List.of(item));
        when(batchDirectory.findDetails(List.of(15L))).thenReturn(Map.of(15L,
                new IBatchDirectoryPort.BatchDetails("Túi thực phẩm", "/uploads/batch.jpg")));

        OrderResponse response = useCase.getOrderById(8L, 100L);

        assertEquals("Túi thực phẩm", response.items().get(0).batchTitle());
        assertEquals("/uploads/batch.jpg", response.items().get(0).imageUrl());
    }

    @Test
    void cancelOrder_pendingPayment_releasesReservationAndEmitsStateChanged() {
        Long customerId = 8L;
        Long orderId = 100L;
        UUID reservationId = UUID.randomUUID();

        OrderEntity order = new OrderEntity();
        order.setId(orderId);
        order.setCustomerId(customerId);
        order.setStoreId(1L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setTotalAmount(new BigDecimal("50000"));
        order.setCommissionAmount(new BigDecimal("7500"));
        order.setStoreEarning(new BigDecimal("42500"));
        order.setReservationId(reservationId);
        order.setAggregateVersion(1L);

        when(orderRepository.findLockedById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId(orderId)).thenReturn(List.of());

        OrderResponse res = useCase.cancelOrder(customerId, orderId, "Không muốn mua nữa");

        assertEquals("CANCELLED", res.status());
        assertEquals("UNPAID", res.paymentStatus());
        assertEquals(2L, res.aggregateVersion());

        verify(inventoryPort).release(eq(reservationId), any());
        verify(outboxPort, times(2)).append(any(EventEnvelope.class));
    }

    @Test
    void cancelOrder_paid_emitsRefundRequiredAndStateChanged() throws Exception {
        Long customerId = 8L;
        Long orderId = 100L;
        UUID reservationId = UUID.randomUUID();

        OrderEntity order = new OrderEntity();
        order.setId(orderId);
        order.setCustomerId(customerId);
        order.setStoreId(1L);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setTotalAmount(new BigDecimal("50000"));
        order.setCommissionAmount(new BigDecimal("7500"));
        order.setStoreEarning(new BigDecimal("42500"));
        order.setReservationId(reservationId);
        order.setAggregateVersion(2L);

        when(orderRepository.findLockedById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId(orderId)).thenReturn(List.of());

        OrderResponse res = useCase.cancelOrder(customerId, orderId, "Đổi ý");

        assertEquals("CANCELLED", res.status());
        assertEquals("REFUND_PENDING", res.paymentStatus());
        assertEquals(3L, res.aggregateVersion());

        ArgumentCaptor<EventEnvelope<?>> events = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outboxPort, times(3)).append(events.capture());
        assertRefundRequired(events.getAllValues(), "CUSTOMER_CANCELLED");
    }

    @Test
    void adminCancelOrder_paid_emitsAdminRefundRequired() throws Exception {
        Long adminId = 1L;
        Long orderId = 101L;
        UUID reservationId = UUID.randomUUID();

        OrderEntity order = new OrderEntity();
        order.setId(orderId);
        order.setCustomerId(8L);
        order.setStoreId(1L);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setTotalAmount(new BigDecimal("60000"));
        order.setCommissionAmount(new BigDecimal("9000"));
        order.setStoreEarning(new BigDecimal("51000"));
        order.setReservationId(reservationId);
        order.setAggregateVersion(2L);

        when(orderRepository.findLockedById(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderItemRepository.findByOrderId(orderId)).thenReturn(List.of());

        OrderResponse res = useCase.adminCancelOrder(adminId, orderId, "Cửa hàng đóng cửa đột xuất");

        assertEquals("CANCELLED", res.status());
        assertEquals("REFUND_PENDING", res.paymentStatus());

        ArgumentCaptor<EventEnvelope<?>> events = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outboxPort, times(3)).append(events.capture());
        assertRefundRequired(events.getAllValues(), "ADMIN_CANCELLED");
    }

    private void assertRefundRequired(List<EventEnvelope<?>> events, String expectedReason) throws Exception {
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        EventEnvelope<?> refundEvent = events.stream()
                .filter(e -> MessagingNames.ORDER_REFUND_REQUIRED_EVENT.equals(e.eventType()))
                .findFirst()
                .orElseThrow();
        JsonNode payload = mapper.readTree(mapper.writeValueAsString(refundEvent)).get("payload");
        assertEquals(expectedReason, payload.get("reason").asText());
        assertEquals(ZoneOffset.ofHours(7), OffsetDateTime.parse(payload.get("cancelledAt").asText()).getOffset());
    }

    @Test
    void cancelOrder_wrongCustomer_throwsForbidden() {
        OrderEntity order = new OrderEntity();
        order.setId(100L);
        order.setCustomerId(99L);

        when(orderRepository.findLockedById(100L)).thenReturn(Optional.of(order));

        assertThrows(OrderException.class, () -> useCase.cancelOrder(8L, 100L, "test"));
    }
}
