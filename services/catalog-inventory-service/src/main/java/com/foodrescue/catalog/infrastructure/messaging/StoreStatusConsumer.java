package com.foodrescue.catalog.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.catalog.application.usecase.StoreStatusProjectionUseCase;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Nhận Store projection snapshots; malformed events go to the DLQ and transient failures are retried. */
@Component
public class StoreStatusConsumer {
    private final ObjectMapper json;
    private final StoreStatusProjectionUseCase projection;

    public StoreStatusConsumer(ObjectMapper json, StoreStatusProjectionUseCase projection) {
        this.json = json;
        this.projection = projection;
    }

    @RabbitListener(queues = CatalogMessaging.STORE_STATUS_QUEUE)
    public void receive(String message) {
        UUID eventId;
        StoreStatusChange change;
        CatalogStore snapshot = null;
        try {
            JsonNode event = json.readTree(message);
            String eventType = event.path("eventType").asText();
            boolean statusEvent = MessagingNames.STORE_STATUS_CHANGED_EVENT.equals(eventType);
            boolean profileEvent = MessagingNames.STORE_PROFILE_CHANGED_EVENT.equals(eventType);
            if (!statusEvent && !profileEvent) {
                throw new IllegalArgumentException("Unsupported store event");
            }
            eventId = UUID.fromString(event.path("eventId").asText());
            JsonNode payload = event.path("payload");
            long storeId = payload.path("storeId").asLong();
            long version = payload.path("version").asLong();
            long ownerId = payload.path("ownerId").asLong();
            if (storeId < 1 || ownerId < 1 || version < 1
                    || !"Store".equals(event.path("aggregateType").asText())
                    || !Long.toString(storeId).equals(event.path("aggregateId").asText())
                    || version != event.path("aggregateVersion").asLong()) {
                throw new IllegalArgumentException("Store event metadata does not match payload");
            }
            if (profileEvent) {
                OffsetDateTime.parse(payload.path("changedAt").asText());
                if (payload.hasNonNull("name")) {
                    snapshot = profileSnapshot(payload, storeId, ownerId, version);
                    change = null;
                } else {
                    change = new StoreStatusChange(storeId, ownerId,
                            StoreProjectionStatus.parseRequired(payload.path("status").asText()),
                            coordinate(payload, "latitude", true), coordinate(payload, "longitude", true), version);
                }
            } else {
                BigDecimal latitude = coordinate(payload, "latitude", false);
                BigDecimal longitude = coordinate(payload, "longitude", false);
                change = new StoreStatusChange(storeId, ownerId,
                        StoreProjectionStatus.parseRequired(payload.path("status").asText()),
                        latitude, longitude, version);
            }
        } catch (JsonProcessingException | DateTimeException | IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid store status event", ex);
        }
        if (snapshot != null) projection.applyProfile(eventId, snapshot);
        else projection.apply(eventId, change);
    }

    private CatalogStore profileSnapshot(JsonNode payload, long storeId, long ownerId, long version) {
        BigDecimal rating = requiredDecimal(payload, "rating");
        long reviewCount = payload.path("reviewCount").asLong(-1);
        String name = requiredText(payload, "name");
        String phone = requiredText(payload, "phone");
        String address = requiredText(payload, "address");
        if (reviewCount < 0 || rating.signum() < 0 || rating.compareTo(BigDecimal.valueOf(5)) > 0
                || name.length() > 200 || phone.length() > 30) {
            throw new IllegalArgumentException("Invalid store profile values");
        }
        return new CatalogStore(storeId, ownerId,
                StoreProjectionStatus.parseRequired(requiredText(payload, "status")).name(),
                coordinate(payload, "latitude", true), coordinate(payload, "longitude", true), version,
                name, nullableText(payload, "description"), phone, address, nullableText(payload, "imageUrl"),
                nullableTime(payload, "openTime"), nullableTime(payload, "closeTime"),
                rating, reviewCount, version);
    }

    private BigDecimal requiredDecimal(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        if (value == null || !value.isNumber()) throw new IllegalArgumentException("Invalid store " + field);
        BigDecimal coordinate = value.decimalValue();
        BigDecimal limit = "latitude".equals(field) ? BigDecimal.valueOf(90) : BigDecimal.valueOf(180);
        if (coordinate.abs().compareTo(limit) > 0) {
            throw new IllegalArgumentException("Out-of-range store coordinate: " + field);
        }
        return coordinate;
    }

    private String requiredText(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        if (value == null || !value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Invalid store " + field);
        }
        return value.asText();
    }

    private String nullableText(JsonNode payload, String field) {
        JsonNode value = payload.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isTextual()) throw new IllegalArgumentException("Invalid store " + field);
        return value.asText();
    }

    private LocalTime nullableTime(JsonNode payload, String field) {
        String value = nullableText(payload, field);
        return value == null ? null : LocalTime.parse(value);
    }

    private BigDecimal coordinate(JsonNode payload, String field, boolean required) {
        JsonNode value = payload.get(field);
        if (value == null || value.isNull()) {
            if (required) throw new IllegalArgumentException("Missing store coordinate: " + field);
            return null;
        }
        if (!value.isNumber()) throw new IllegalArgumentException("Invalid store coordinate: " + field);
        return value.decimalValue();
    }
}
