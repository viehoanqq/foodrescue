package com.foodrescue.order.application.usecase;

import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderItemEntity;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shared Outbox payload builders and timezone formatting for order integration events. */
public final class OrderOutboxSupport {
    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private OrderOutboxSupport() {}

    public static String toIsoOffset(LocalDateTime localDateTime) {
        return localDateTime == null ? null : localDateTime.atZone(VIETNAM_ZONE).toOffsetDateTime().toString();
    }

    public static EventEnvelope<Map<String, Object>> stateChangedEvent(
            OrderEntity order, List<OrderItemEntity> items, UUID correlationId, Long actorId) {
        Map<String, Object> statePayload = new LinkedHashMap<>();
        statePayload.put("orderId", order.getId());
        statePayload.put("storeId", order.getStoreId());
        statePayload.put("customerId", order.getCustomerId());
        statePayload.put("status", order.getStatus().name());
        statePayload.put("paymentStatus", order.getPaymentStatus().name());
        statePayload.put("totalAmount", order.getTotalAmount().longValue());
        statePayload.put("commissionAmount", order.getCommissionAmount().longValue());
        statePayload.put("storeEarning", order.getStoreEarning().longValue());
        statePayload.put("completedAt", toIsoOffset(order.getCompletedAt()));
        statePayload.put("reservationId", order.getReservationId() != null ? order.getReservationId().toString() : null);
        statePayload.put("items", items.stream()
                .map(it -> Map.of("batchId", it.getBatchId(), "quantity", it.getQuantity()))
                .toList());

        return EventEnvelope.create(
                MessagingNames.ORDER_STATE_CHANGED_EVENT,
                "Order",
                order.getId().toString(),
                order.getAggregateVersion(),
                correlationId,
                null,
                actorId,
                statePayload);
    }

    public static EventEnvelope<Map<String, Object>> paymentConfirmedEmailEvent(
            OrderEntity order, List<OrderItemEntity> items, UUID correlationId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.getId());
        payload.put("orderCode", order.getOrderCode());
        payload.put("pickupCode", order.getPickupCode());
        payload.put("customerId", order.getCustomerId());
        payload.put("storeId", order.getStoreId());
        payload.put("totalAmount", order.getTotalAmount().longValue());
        payload.put("pickupStart", toIsoOffset(order.getPickupStart()));
        payload.put("pickupEnd", toIsoOffset(order.getPickupEnd()));
        payload.put("items", items.stream()
                .map(item -> Map.of(
                        "batchId", item.getBatchId(),
                        "quantity", item.getQuantity(),
                        "subtotal", item.getSubtotal().longValue()))
                .toList());

        return EventEnvelope.create(
                MessagingNames.ORDER_PAYMENT_CONFIRMED_EVENT,
                "Order",
                order.getId().toString(),
                order.getAggregateVersion(),
                correlationId,
                null,
                order.getCustomerId(),
                payload);
    }

    public static EventEnvelope<Map<String, Object>> refundRequiredEvent(
            OrderEntity order, String refundReasonCode, LocalDateTime cancelledAt, UUID correlationId, Long actorId) {
        Map<String, Object> refundPayload = new LinkedHashMap<>();
        refundPayload.put("orderId", order.getId());
        refundPayload.put("amount", order.getTotalAmount().longValue());
        refundPayload.put("reason", refundReasonCode);
        refundPayload.put("cancelledAt", toIsoOffset(cancelledAt));

        return EventEnvelope.create(
                MessagingNames.ORDER_REFUND_REQUIRED_EVENT,
                "Order",
                order.getId().toString(),
                order.getAggregateVersion(),
                correlationId,
                null,
                actorId,
                refundPayload);
    }
}
