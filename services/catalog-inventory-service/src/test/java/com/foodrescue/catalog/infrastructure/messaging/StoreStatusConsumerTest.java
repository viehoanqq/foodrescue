package com.foodrescue.catalog.infrastructure.messaging;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.catalog.application.usecase.StoreStatusProjectionUseCase;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.util.UUID;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

class StoreStatusConsumerTest {
    private final StoreStatusProjectionUseCase useCase = mock(StoreStatusProjectionUseCase.class);
    private final StoreStatusConsumer consumer = new StoreStatusConsumer(new ObjectMapper(), useCase);
    private final UUID eventId = UUID.fromString("22b50d8d-cfe3-487a-bd6d-8538fda2d7e1");

    private String message(String eventType, String aggregateId, int aggregateVersion, String status, int version) {
        return """
                {"eventId":"%s","eventType":"%s","schemaVersion":1,"aggregateType":"Store",
                 "aggregateId":"%s","aggregateVersion":%d,
                 "payload":{"storeId":15,"ownerId":7,"status":"%s","version":%d}}
                """.formatted(eventId, eventType, aggregateId, aggregateVersion, status, version);
    }

    @Test
    void validEventIsForwardedToUseCase() {
        consumer.receive(message("store.status-changed.v1", "15", 2, "APPROVED", 2));

        verify(useCase).apply(eventId, new StoreStatusChange(15L, 7L, StoreProjectionStatus.APPROVED, 2L));
    }

    @Test
    void profileEventIsForwardedWithCoordinates() {
        String message = """
                {"eventId":"%s","eventType":"store.profile-changed.v1","schemaVersion":1,
                 "aggregateType":"Store","aggregateId":"15","aggregateVersion":3,
                 "payload":{"storeId":15,"ownerId":7,"status":"APPROVED","latitude":10.78,
                 "longitude":106.69,"version":3,"changedAt":"2026-12-01T10:00:00Z"}}
                """.formatted(eventId);

        consumer.receive(message);

        verify(useCase).apply(eventId, new StoreStatusChange(15L, 7L, StoreProjectionStatus.APPROVED,
                new BigDecimal("10.78"), new BigDecimal("106.69"), 3L));
    }

    @Test
    void fullProfileEventIsForwardedAsSnapshot() {
        String message = """
                {"eventId":"%s","eventType":"store.profile-changed.v1","schemaVersion":1,
                 "aggregateType":"Store","aggregateId":"15","aggregateVersion":4,
                 "payload":{"storeId":15,"ownerId":7,"status":"APPROVED","name":"Store A",
                 "description":null,"phone":"0900000000","address":"Address","imageUrl":null,
                 "latitude":10.78,"longitude":106.69,"openTime":"08:00:00","closeTime":"21:00:00",
                 "rating":4.5,"reviewCount":2,"version":4,"changedAt":"2026-12-01T10:00:00Z"}}
                """.formatted(eventId);

        consumer.receive(message);

        verify(useCase).applyProfile(eq(eventId), eq(new CatalogStore(15L, 7L, "APPROVED",
                new BigDecimal("10.78"), new BigDecimal("106.69"), 4L, "Store A", null,
                "0900000000", "Address", null, java.time.LocalTime.of(8, 0),
                java.time.LocalTime.of(21, 0), new BigDecimal("4.5"), 2, 4L)));
        verify(useCase, never()).apply(eq(eventId), any(StoreStatusChange.class));
    }

    @Test
    void malformedOrMismatchedEventsGoToDeadLetterQueue() {
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.receive("not json"));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> consumer.receive(message("order.state-changed.v1", "15", 2, "APPROVED", 2)));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> consumer.receive(message("store.status-changed.v1", "99", 2, "APPROVED", 2)));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> consumer.receive(message("store.status-changed.v1", "15", 3, "APPROVED", 2)));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> consumer.receive(message("store.status-changed.v1", "15", 2, "UNKNOWN", 2)));
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.receive("""
                {"eventId":"%s","eventType":"store.profile-changed.v1","schemaVersion":1,
                 "aggregateType":"Store","aggregateId":"15","aggregateVersion":3,
                 "payload":{"storeId":15,"ownerId":7,"status":"APPROVED","latitude":100,
                 "longitude":106.69,"version":3}}
                """.formatted(eventId)));
        verifyNoInteractions(useCase);
    }
}
