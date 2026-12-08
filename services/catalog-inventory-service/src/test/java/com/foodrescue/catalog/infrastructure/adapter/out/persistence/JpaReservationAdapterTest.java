package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.enums.BatchStatus;
import com.foodrescue.catalog.domain.model.enums.ReservationStatus;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.RescueBatchEntity;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StockMovementEntity;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StockReservationEntity;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StockReservationItemEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

/** Test nhanh logic commit/release báº±ng mock repository (khÃ´ng cáº§n Postgres). */
class JpaReservationAdapterTest {
    private final ISpringDataRescueBatchRepository batches = mock(ISpringDataRescueBatchRepository.class);
    private final ISpringDataStockReservationRepository reservations = mock(ISpringDataStockReservationRepository.class);
    private final ISpringDataStockReservationItemRepository items = mock(ISpringDataStockReservationItemRepository.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private JpaReservationAdapter adapter;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        adapter = new JpaReservationAdapter(batches, reservations, items, new ObjectMapper().findAndRegisterModules());
        ReflectionTestUtils.setField(adapter, "entityManager", entityManager);
    }

    private StockReservationEntity reservation(ReservationStatus status, long version) {
        StockReservationEntity r = new StockReservationEntity();
        r.setReservationId(id);
        r.setOrderId(7L);
        r.setStatus(status);
        r.setAggregateVersion(version);
        r.setPickupStart(LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")));
        r.setPickupEnd(LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusHours(2));
        r.setExpiresAt(OffsetDateTime.now().plusMinutes(15));
        r.setCreatedAt(OffsetDateTime.now());
        when(reservations.findForUpdateByReservationId(id)).thenReturn(Optional.of(r));
        when(reservations.findById(id)).thenReturn(Optional.of(r));
        when(items.findByReservationIdOrderByBatchId(id)).thenReturn(List.of());
        return r;
    }

    private void oneItem(RescueBatchEntity batch) {
        StockReservationItemEntity item = new StockReservationItemEntity();
        item.setReservationId(id);
        item.setBatchId(5L);
        item.setQuantity(2);
        item.setUnitPrice(BigDecimal.valueOf(30000));
        when(items.findByReservationIdOrderByBatchId(id)).thenReturn(List.of(item));
        when(batches.findForUpdateByIdAndDeletedAtIsNull(5L)).thenReturn(Optional.ofNullable(batch));
    }

    private RescueBatchEntity batch(BatchStatus status, int remaining) {
        RescueBatchEntity b = new RescueBatchEntity();
        b.setId(5L);
        b.setStatus(status);
        b.setRemainingQuantity(remaining);
        b.setPickupEnd(LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusHours(3));
        b.setAggregateVersion(1L);
        return b;
    }

    @Test
    void commitHeldMovesToCommittedAndBumpsVersion() {
        StockReservationEntity r = reservation(ReservationStatus.HELD, 1);

        assertEquals("COMMITTED", adapter.commit(id).status());
        assertEquals(ReservationStatus.COMMITTED, r.getStatus());
        assertEquals(2, r.getAggregateVersion());
    }

    @Test
    void commitIsIdempotentOnCommitted() {
        StockReservationEntity r = reservation(ReservationStatus.COMMITTED, 2);

        assertEquals("COMMITTED", adapter.commit(id).status());
        assertEquals(2, r.getAggregateVersion());
        verify(reservations, never()).saveAndFlush(any());
    }

    @Test
    void commitAfterReleaseOrExpireIsConflict() {
        for (ReservationStatus status : List.of(ReservationStatus.RELEASED, ReservationStatus.EXPIRED)) {
            reservation(status, 2);
            CatalogException e = assertThrows(CatalogException.class, () -> adapter.commit(id));
            assertEquals("RESERVATION_CONFLICT", e.code());
        }
    }

    @Test
    void commitUnknownReservationIsNotFound() {
        when(reservations.findForUpdateByReservationId(id)).thenReturn(Optional.empty());
        CatalogException e = assertThrows(CatalogException.class, () -> adapter.commit(id));
        assertEquals("RESERVATION_NOT_FOUND", e.code());
    }

    @Test
    void releaseHeldUsesVersion2AndReturnsStock() {
        StockReservationEntity r = reservation(ReservationStatus.HELD, 1);
        RescueBatchEntity b = batch(BatchStatus.SOLD_OUT, 0);
        oneItem(b);

        adapter.release(id);

        assertEquals(ReservationStatus.RELEASED, r.getStatus());
        assertEquals(2, r.getAggregateVersion());
        assertEquals(2, b.getRemainingQuantity());
        assertEquals(BatchStatus.AVAILABLE, b.getStatus());
        ArgumentCaptor<Object> persisted = ArgumentCaptor.forClass(Object.class);
        verify(entityManager, times(2)).persist(persisted.capture());
        assertEquals(1, persisted.getAllValues().stream().filter(StockMovementEntity.class::isInstance).count());
        OutboxEventEntity outbox = persisted.getAllValues().stream().filter(OutboxEventEntity.class::isInstance)
                .map(OutboxEventEntity.class::cast).findFirst().orElseThrow();
        assertEquals(true, outbox.getPayload().get("payload").has("releasedAt"));
    }

    @Test
    void releaseCommittedUsesVersion3() {
        StockReservationEntity r = reservation(ReservationStatus.COMMITTED, 2);
        oneItem(batch(BatchStatus.AVAILABLE, 4));

        adapter.release(id);

        assertEquals(3, r.getAggregateVersion());
    }

    @Test
    void releaseIsIdempotentOnReleased() {
        StockReservationEntity r = reservation(ReservationStatus.RELEASED, 2);

        assertEquals("RELEASED", adapter.release(id).status());
        assertEquals(2, r.getAggregateVersion());
        verify(entityManager, never()).persist(any());
    }

    @Test
    void releaseIsIdempotentOnExpiredWithoutReturningStockAgain() {
        StockReservationEntity r = reservation(ReservationStatus.EXPIRED, 2);

        assertEquals("EXPIRED", adapter.release(id).status());
        assertEquals(2, r.getAggregateVersion());
        verify(entityManager, never()).persist(any());
        verify(batches, never()).findForUpdateByIdAndDeletedAtIsNull(any());
    }

    @Test
    void releaseSkipsCancelledOrMissingBatchButStillReleases() {
        StockReservationEntity r = reservation(ReservationStatus.COMMITTED, 2);
        RescueBatchEntity cancelled = batch(BatchStatus.CANCELLED, 0);
        oneItem(cancelled);

        adapter.release(id);

        assertEquals(ReservationStatus.RELEASED, r.getStatus());
        assertEquals(0, cancelled.getRemainingQuantity());

        StockReservationEntity r2 = reservation(ReservationStatus.HELD, 1);
        oneItem(null);
        adapter.release(id);
        assertEquals(ReservationStatus.RELEASED, r2.getStatus());
    }

    @Test
    void expiryReturnsStockAndClosesHeldReservationOnce() {
        StockReservationEntity r = reservation(ReservationStatus.HELD, 1);
        r.setExpiresAt(OffsetDateTime.now().minusMinutes(6));
        RescueBatchEntity b = batch(BatchStatus.SOLD_OUT, 0);
        oneItem(b);
        Query query = mock(Query.class);
        when(entityManager.createNativeQuery(any())).thenReturn(query);
        when(query.setParameter(any(String.class), any())).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(id));

        assertEquals(1, adapter.expireDueReservations(Instant.now().minus(Duration.ofMinutes(5))));
        assertEquals(ReservationStatus.EXPIRED, r.getStatus());
        assertEquals(2, b.getRemainingQuantity());
        assertEquals(BatchStatus.AVAILABLE, b.getStatus());
        verify(entityManager, times(2)).persist(any());

        assertEquals(0, adapter.expireDueReservations(Instant.now().minus(Duration.ofMinutes(5))));
        verify(entityManager, times(2)).persist(any());
    }

    @Test
    void expiryClosesReservationWithoutRestockingCancelledBatch() {
        StockReservationEntity r = reservation(ReservationStatus.HELD, 1);
        r.setExpiresAt(OffsetDateTime.now().minusMinutes(6));
        RescueBatchEntity cancelled = batch(BatchStatus.CANCELLED, 0);
        oneItem(cancelled);
        Query query = mock(Query.class);
        when(entityManager.createNativeQuery(any())).thenReturn(query);
        when(query.setParameter(any(String.class), any())).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(id));

        assertEquals(1, adapter.expireDueReservations(Instant.now().minus(Duration.ofMinutes(5))));

        assertEquals(ReservationStatus.EXPIRED, r.getStatus());
        assertEquals(0, cancelled.getRemainingQuantity());
        verify(entityManager).persist(any(OutboxEventEntity.class));
        verify(entityManager, never()).persist(any(StockMovementEntity.class));
    }
}
