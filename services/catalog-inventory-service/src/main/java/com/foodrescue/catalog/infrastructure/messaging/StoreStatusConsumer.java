package com.foodrescue.catalog.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.catalog.application.usecase.StoreStatusProjectionUseCase;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;
import java.time.DateTimeException;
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
            if (!"Store".equals(event.path("aggregateType").asText())
                    || !Long.toString(storeId).equals(event.path("aggregateId").asText())
                    || version != event.path("aggregateVersion").asLong()) {
                throw new IllegalArgumentException("Store event metadata does not match payload");
            }
            if (profileEvent) OffsetDateTime.parse(payload.path("changedAt").asText());
            BigDecimal latitude = coordinate(payload, "latitude", profileEvent);
            BigDecimal longitude = coordinate(payload, "longitude", profileEvent);
            change = new StoreStatusChange(storeId, payload.path("ownerId").asLong(),
                    StoreProjectionStatus.parseRequired(payload.path("status").asText()),
                    latitude, longitude, version);
        } catch (JsonProcessingException | DateTimeException | IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid store status event", ex);
        }
        projection.apply(eventId, change);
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
