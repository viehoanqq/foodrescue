package com.foodrescue.store.infrastructure.adapter.out.persistence;

import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.store.application.port.out.IOutboxPort;
import com.foodrescue.store.application.usecase.AdminStoreUseCase;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.StoreView;
import com.foodrescue.store.domain.model.enums.StoreStatus;
import com.foodrescue.store.infrastructure.adapter.out.persistence.entity.StoreEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class JpaAdminStoreRepositoryTest {
    private final IJpaStoreRepository stores = mock(IJpaStoreRepository.class);
    private final IOutboxPort outbox = mock(IOutboxPort.class);
    private final StoreProfileEventPublisher profileEvents = mock(StoreProfileEventPublisher.class);
    private final JpaAdminStoreRepository repository =
            new JpaAdminStoreRepository(stores, outbox, profileEvents);
    private final AdminStoreUseCase useCase = new AdminStoreUseCase(repository);

    @Test
    void approveSavesStatusAndEmitsStoreStatusChangedAndAuditOutboxEvents() {
        StoreEntity pending = pendingStore(7L, 5L);
        when(stores.findById(7L)).thenReturn(Optional.of(pending));
        when(stores.findLockedById(7L)).thenReturn(Optional.of(pending));
        when(stores.saveAndFlush(any(StoreEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        StoreView.Admin approved = useCase.approve(7L, 1L, new BigDecimal("18.00"));

        assertEquals("APPROVED", approved.status());
        assertEquals(new BigDecimal("18.00"), approved.commissionRate());
        assertEquals(2L, pending.getAggregateVersion());
        assertNull(approved.rejectReason());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<EventEnvelope<?>> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(outbox, times(2)).append(captor.capture());

        List<EventEnvelope<?>> events = captor.getAllValues();
        EventEnvelope<?> statusEvent = events.get(0);
        assertEquals(MessagingNames.STORE_STATUS_CHANGED_EVENT, statusEvent.eventType());
        assertEquals("Store", statusEvent.aggregateType());
        assertEquals("7", statusEvent.aggregateId());
        assertEquals(2L, statusEvent.aggregateVersion());
        assertEquals(1L, statusEvent.actorId());

        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) statusEvent.payload();
        assertEquals(7L, payload.get("storeId"));
        assertEquals(5L, payload.get("ownerId"));
        assertEquals("APPROVED", payload.get("status"));
        assertEquals(new BigDecimal("18.00"), payload.get("commissionRate"));
        assertEquals(2L, payload.get("version"));
        assertDoesNotThrow(() -> Instant.parse((String) payload.get("changedAt")));

        EventEnvelope<?> auditEvent = events.get(1);
        assertEquals(MessagingNames.AUDIT_ACTION_EVENT, auditEvent.eventType());
        assertEquals(statusEvent.correlationId(), auditEvent.correlationId());
        @SuppressWarnings("unchecked")
        Map<String, Object> auditPayload = (Map<String, Object>) auditEvent.payload();
        assertEquals("STORE_APPROVED", auditPayload.get("action"));
        assertEquals("STORE", auditPayload.get("entityType"));
        assertEquals(7L, auditPayload.get("entityId"));
    }

    @Test
    void approveRejectsAlreadyApprovedStoreWithoutEmittingOutboxEvents() {
        StoreEntity alreadyApproved = pendingStore(7L, 5L);
        alreadyApproved.setStatus(StoreStatus.APPROVED);
        when(stores.findById(7L)).thenReturn(Optional.of(alreadyApproved));
        when(stores.findLockedById(7L)).thenReturn(Optional.of(alreadyApproved));

        StoreException ex = assertThrows(StoreException.class,
                () -> useCase.approve(7L, 1L, new BigDecimal("15.00")));

        assertEquals(409, ex.status());
        assertEquals("STORE_STATUS_CONFLICT", ex.code());
        verifyNoInteractions(outbox);
    }

    private StoreEntity pendingStore(Long id, Long ownerId) {
        StoreEntity store = new StoreEntity();
        store.setId(id);
        store.setOwnerId(ownerId);
        store.setName("Tiệm Bánh Xanh");
        store.setPhone("0901234567");
        store.setAddress("105 An Dương Vương");
        store.setLatitude(new BigDecimal("10.76295"));
        store.setLongitude(new BigDecimal("106.68117"));
        store.setLicenseImageUrl("/uploads/images/license.png");
        store.setOpenTime(LocalTime.of(8, 0));
        store.setCloseTime(LocalTime.of(21, 0));
        store.setStatus(StoreStatus.PENDING);
        store.setCommissionRate(new BigDecimal("15.00"));
        store.setBankName("VCB");
        store.setBankAccountNo("0123456789");
        store.setBankAccountName("NGUYEN VAN A");
        store.setCreatedAt(LocalDateTime.now());
        store.setAggregateVersion(1L);
        return store;
    }
}
