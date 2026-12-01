package com.foodrescue.identity.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

/** Validates and parses store.status-changed.v1 envelopes shared across Identity listeners. */
record StoreStatusEvent(
        UUID eventId,
        long storeId,
        long ownerId,
        long version,
        StoreProjectionStatus status,
        BigDecimal commissionRate,
        Instant changedAt) {

    static StoreStatusEvent parse(ObjectMapper json, String message) {
        try {
            JsonNode event = json.readTree(message);
            if (!MessagingNames.STORE_STATUS_CHANGED_EVENT.equals(event.path("eventType").asText())) {
                throw new IllegalArgumentException("Unsupported store event");
            }
            UUID eventId = UUID.fromString(event.path("eventId").asText());
            JsonNode payload = event.path("payload");
            long storeId = payload.path("storeId").asLong();
            long ownerId = payload.path("ownerId").asLong();
            long version = payload.path("version").asLong();
            StoreProjectionStatus projectionStatus = StoreProjectionStatus.tryParse(payload.path("status").asText())
                    .orElse(null);
            if (storeId <= 0 || ownerId <= 0 || version <= 0
                    || version != event.path("aggregateVersion").asLong()
                    || !"Store".equals(event.path("aggregateType").asText())
                    || !Long.toString(storeId).equals(event.path("aggregateId").asText())
                    || projectionStatus == null) {
                throw new IllegalArgumentException("Invalid store status payload");
            }
            BigDecimal commissionRate = payload.path("commissionRate").isNumber()
                    ? payload.path("commissionRate").decimalValue()
                    : null;
            Instant changedAt = parseInstantOrNull(payload.path("changedAt"));
            if (changedAt == null) {
                changedAt = parseInstantOrNull(event.path("occurredAt"));
            }
            return new StoreStatusEvent(eventId, storeId, ownerId, version, projectionStatus, commissionRate, changedAt);
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid store status event", ex);
        }
    }

    private static Instant parseInstantOrNull(JsonNode node) {
        if (!node.isTextual() || node.textValue().isBlank()) {
            return null;
        }
        try {
            return Instant.parse(node.textValue());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid timestamp in store status event", ex);
        }
    }
}
