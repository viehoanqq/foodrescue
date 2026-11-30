package com.foodrescue.order.application.usecase;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderCompletionEventTest {
    private final SpringDataOrderRepository orders = mock(SpringDataOrderRepository.class);
    private final SpringDataOrderItemRepository items = mock(SpringDataOrderItemRepository.class);
    private final IInventoryPort inventory = mock(IInventoryPort.class);
    private final IOutboxPort outbox = mock(IOutboxPort.class);
    private final OrderSchedulerUseCase scheduler = new OrderSchedulerUseCase(orders, items, inventory, outbox);

    @Test
    void handoverEventCanBeParsedByFinanceWithoutChangingLocalCompletionTime() throws Exception {
        OrderEntity order = order();
        order.setPickupCode("ABC123");
        order.setPickupStart(LocalDateTime.now().minusHours(1));
        order.setPickupEnd(LocalDateTime.now().plusHours(1));
        when(orders.findLockedByPickupCode("ABC123")).thenReturn(Optional.of(order));
        when(orders.save(order)).thenReturn(order);

        new StorePickupUseCase(orders, items, outbox).handover(2L, 3L, "ABC123");

        assertCompletionTime(order);
    }

    @Test
    void noShowEventCanBeParsedByFinanceWithoutChangingLocalCompletionTime() throws Exception {
        OrderEntity order = order();
        order.setPickupEnd(LocalDateTime.now().minusHours(1));
        when(orders.findNoShowOrderIds(eq(OrderStatus.CONFIRMED), any())).thenReturn(List.of(1L));
        when(orders.findLockedById(1L)).thenReturn(Optional.of(order));

        scheduler.markNoShowOrders();

        assertCompletionTime(order);
    }

    @Test
    void unpaidExpiryEventKeepsCompletionTimeNull() throws Exception {
        OrderEntity order = order();
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setPaymentStatus(PaymentStatus.UNPAID);
        order.setPaymentExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(orders.findExpiredPendingOrderIds(eq(OrderStatus.PENDING_PAYMENT), any())).thenReturn(List.of(1L));
        when(orders.findLockedById(1L)).thenReturn(Optional.of(order));

        scheduler.expireUnpaidOrders();

        assertTrue(statePayload().get("completedAt").isNull());
    }

    private OrderEntity order() {
        OrderEntity order = new OrderEntity();
        order.setId(1L);
        order.setStoreId(2L);
        order.setCustomerId(8L);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setTotalAmount(new BigDecimal("50000"));
        order.setCommissionAmount(new BigDecimal("7500"));
        order.setStoreEarning(new BigDecimal("42500"));
        when(items.findByOrderId(1L)).thenReturn(List.of());
        return order;
    }

    private void assertCompletionTime(OrderEntity order) throws Exception {
        OffsetDateTime completed = OffsetDateTime.parse(statePayload().get("completedAt").asText());
        assertEquals(ZoneOffset.ofHours(7), completed.getOffset());
        assertEquals(order.getCompletedAt(), completed.toLocalDateTime());
    }

    private com.fasterxml.jackson.databind.JsonNode statePayload() throws Exception {
        ArgumentCaptor<EventEnvelope<?>> events = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outbox, atLeastOnce()).append(events.capture());
        EventEnvelope<?> state = events.getAllValues().stream()
                .filter(event -> MessagingNames.ORDER_STATE_CHANGED_EVENT.equals(event.eventType()))
                .findFirst().orElseThrow();
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        return mapper.readTree(mapper.writeValueAsString(state)).get("payload");
    }
}
