package com.foodrescue.order.application.usecase;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.order.application.port.out.IInboxPort;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.domain.model.enums.ReservationCommitStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderItemEntity;
import com.foodrescue.order.infrastructure.messaging.consumer.BatchCancelledConsumer;
import com.foodrescue.order.infrastructure.messaging.consumer.PaymentResultsConsumer;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrderRefundEventTest {
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final IInboxPort inbox = mock(IInboxPort.class);
    private final SpringDataOrderRepository orders = mock(SpringDataOrderRepository.class);
    private final SpringDataOrderItemRepository items = mock(SpringDataOrderItemRepository.class);
    private final IInventoryPort inventory = mock(IInventoryPort.class);
    private final IOutboxPort outbox = mock(IOutboxPort.class);

    @Test
    void successfulPaymentEmitsCustomerEmailEventWithOrderDetails() throws Exception {
        OrderEntity order = baseOrder(OrderStatus.PENDING_PAYMENT, PaymentStatus.UNPAID);
        order.setReservationId(UUID.randomUUID());
        order.setPickupCode("A1B2C3");
        order.setPickupStart(LocalDateTime.of(2026, 12, 6, 15, 5));
        order.setPickupEnd(LocalDateTime.of(2026, 12, 6, 17, 5));
        OrderItemEntity item = new OrderItemEntity();
        item.setOrderId(10L);
        item.setBatchId(5L);
        item.setQuantity(2);
        item.setSubtotal(new BigDecimal("50000"));
        when(inbox.claim(eq(MessagingNames.ORDER_PAYMENT_RESULTS_QUEUE), any())).thenReturn(true);
        when(orders.findLockedById(10L)).thenReturn(Optional.of(order));
        when(orders.save(order)).thenReturn(order);
        when(items.findByOrderId(10L)).thenReturn(List.of(item));

        String message = mapper.writeValueAsString(EventEnvelope.create(
                MessagingNames.PAYMENT_SUCCEEDED_EVENT,
                "Payment",
                "1",
                2L,
                UUID.randomUUID(),
                null,
                null,
                Map.of("orderId", 10L, "amount", 50000L)));

        new PaymentResultsConsumer(inbox, mapper, orders, items, outbox).receive(message);

        assertEquals(ReservationCommitStatus.PENDING, order.getReservationCommitStatus());
        JsonNode payload = capturePayload(MessagingNames.ORDER_PAYMENT_CONFIRMED_EVENT);
        assertEquals(10L, payload.get("orderId").asLong());
        JsonNode auditPayload = capturePayload(MessagingNames.AUDIT_ACTION_EVENT);
        assertTrue(auditPayload.get("entityId").isIntegralNumber());
        assertEquals(10L, auditPayload.get("entityId").asLong());
        assertEquals("FR-261201-1000", payload.get("orderCode").asText());
        assertEquals("A1B2C3", payload.get("pickupCode").asText());
        assertEquals(8L, payload.get("customerId").asLong());
        assertEquals(50000L, payload.get("totalAmount").asLong());
        assertEquals("2026-12-06T15:05+07:00", payload.get("pickupStart").asText());
        assertEquals(5L, payload.get("items").get(0).get("batchId").asLong());
        assertEquals(2, payload.get("items").get(0).get("quantity").asInt());
        assertEquals(50000L, payload.get("items").get(0).get("subtotal").asLong());
    }

    @Test
    void latePaymentEmitsContractCompliantRefundRequiredEvent() throws Exception {
        OrderEntity order = baseOrder(OrderStatus.EXPIRED, PaymentStatus.UNPAID);
        when(inbox.claim(eq(MessagingNames.ORDER_PAYMENT_RESULTS_QUEUE), any())).thenReturn(true);
        when(orders.findLockedById(10L)).thenReturn(Optional.of(order));
        when(orders.save(order)).thenReturn(order);
        when(items.findByOrderId(10L)).thenReturn(List.of());

        String message = mapper.writeValueAsString(EventEnvelope.create(
                MessagingNames.PAYMENT_SUCCEEDED_EVENT,
                "Payment",
                "1",
                2L,
                UUID.randomUUID(),
                null,
                null,
                Map.of("orderId", 10L, "amount", 50000L)));

        new PaymentResultsConsumer(inbox, mapper, orders, items, outbox).receive(message);

        JsonNode payload = captureRefundRequiredPayload();
        assertEquals("LATE_PAYMENT", payload.get("reason").asText());
        assertEquals(ZoneOffset.ofHours(7), OffsetDateTime.parse(payload.get("cancelledAt").asText()).getOffset());
    }

    @Test
    void batchCancelledEmitsContractCompliantRefundRequiredEvent() throws Exception {
        OrderEntity order = baseOrder(OrderStatus.CONFIRMED, PaymentStatus.PAID);
        OrderItemEntity item = new OrderItemEntity();
        item.setOrderId(10L);
        item.setBatchId(5L);
        item.setQuantity(1);
        when(inbox.claim(eq(MessagingNames.ORDER_BATCH_CANCELLED_QUEUE), any())).thenReturn(true);
        when(items.findByBatchId(5L)).thenReturn(List.of(item));
        when(items.findByOrderId(10L)).thenReturn(List.of(item));
        when(orders.findLockedById(10L)).thenReturn(Optional.of(order));
        when(orders.save(order)).thenReturn(order);

        String message = mapper.writeValueAsString(EventEnvelope.create(
                MessagingNames.CATALOG_BATCH_CANCELLED_EVENT,
                "RescueBatch",
                "5",
                2L,
                UUID.randomUUID(),
                null,
                99L,
                Map.of("batchId", 5L, "storeId", 2L, "reason", "Hết hàng cuối ngày", "cancelledAt", "2026-12-01T10:00:00+07:00")));

        new BatchCancelledConsumer(inbox, mapper, orders, items, inventory, outbox).receive(message);

        JsonNode payload = captureRefundRequiredPayload();
        assertEquals("BATCH_CANCELLED", payload.get("reason").asText());
        assertEquals(ZoneOffset.ofHours(7), OffsetDateTime.parse(payload.get("cancelledAt").asText()).getOffset());
    }

    private OrderEntity baseOrder(OrderStatus status, PaymentStatus paymentStatus) {
        OrderEntity order = new OrderEntity();
        order.setId(10L);
        order.setOrderCode("FR-261201-1000");
        order.setCustomerId(8L);
        order.setStoreId(2L);
        order.setStatus(status);
        order.setPaymentStatus(paymentStatus);
        order.setTotalAmount(new BigDecimal("50000"));
        order.setCommissionAmount(new BigDecimal("7500"));
        order.setStoreEarning(new BigDecimal("42500"));
        order.setAggregateVersion(2L);
        return order;
    }

    private JsonNode captureRefundRequiredPayload() throws Exception {
        return capturePayload(MessagingNames.ORDER_REFUND_REQUIRED_EVENT);
    }

    private JsonNode capturePayload(String eventType) throws Exception {
        ArgumentCaptor<EventEnvelope<?>> events = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outbox, atLeastOnce()).append(events.capture());
        EventEnvelope<?> event = events.getAllValues().stream()
                .filter(e -> eventType.equals(e.eventType()))
                .findFirst()
                .orElseThrow();
        return mapper.readTree(mapper.writeValueAsString(event)).get("payload");
    }
}
