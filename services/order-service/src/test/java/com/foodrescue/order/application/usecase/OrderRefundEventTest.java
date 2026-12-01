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
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderItemEntity;
import com.foodrescue.order.infrastructure.messaging.consumer.BatchCancelledConsumer;
import com.foodrescue.order.infrastructure.messaging.consumer.PaymentResultsConsumer;
import java.math.BigDecimal;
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

        new PaymentResultsConsumer(inbox, mapper, orders, items, inventory, outbox).receive(message);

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
        ArgumentCaptor<EventEnvelope<?>> events = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outbox, atLeastOnce()).append(events.capture());
        EventEnvelope<?> refundEvent = events.getAllValues().stream()
                .filter(e -> MessagingNames.ORDER_REFUND_REQUIRED_EVENT.equals(e.eventType()))
                .findFirst()
                .orElseThrow();
        return mapper.readTree(mapper.writeValueAsString(refundEvent)).get("payload");
    }
}
