package com.foodrescue.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.foodrescue.catalog.application.port.out.IBatchManagementRepository;
import com.foodrescue.catalog.application.port.out.IOutboxPort;
import com.foodrescue.catalog.application.port.out.IStoreOwnerLookupPort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.Actor;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.RescueBatch;
import com.foodrescue.catalog.domain.model.StockMovement;
import com.foodrescue.catalog.domain.model.enums.BatchStatus;
import com.foodrescue.catalog.domain.model.enums.StockMovementReason;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class BatchManagementUseCaseTest {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final IBatchManagementRepository batches = mock(IBatchManagementRepository.class);
    private final IStoreProjectionRepository projections = mock(IStoreProjectionRepository.class);
    private final IStoreOwnerLookupPort ownerLookup = mock(IStoreOwnerLookupPort.class);
    private final com.foodrescue.catalog.application.port.out.IStoreStatusPort storeStatus =
            mock(com.foodrescue.catalog.application.port.out.IStoreStatusPort.class);
    private final IOutboxPort outbox = mock(IOutboxPort.class);
    private final BatchManagementUseCase useCase = new BatchManagementUseCase(
            batches, new CatalogStoreAccess(projections, ownerLookup, storeStatus), outbox);
    private final Actor staff = new Actor(30L, "STORE_STAFF", 15L);
    private final RescueBatch batch = new RescueBatch(5L, 15L, 2L, "Túi", null, null,
            BigDecimal.valueOf(100_000), BigDecimal.valueOf(50_000), 5, 2,
            now().plusHours(1), now().plusHours(2), BatchStatus.AVAILABLE, now(), 3L, false);

    private static LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE);
    }

    private void approvedStore() {
        CatalogStore approved = new CatalogStore(15L, 7L, "APPROVED", 2L);
        when(projections.findByStoreId(15L)).thenReturn(Optional.of(approved));
        when(storeStatus.findByStoreId(15L)).thenReturn(Optional.of(approved));
    }

    @Test
    void staffRemovalWritesNegativeAppendOnlyMovementAndAudit() {
        approvedStore();
        when(batches.findForUpdate(15L, 5L)).thenReturn(Optional.of(batch));
        when(batches.save(any())).thenAnswer(call -> call.getArgument(0));

        RescueBatch changed = useCase.adjustStock(staff, 5L, 1, "REMOVED", "Hàng hỏng");

        assertEquals(1, changed.remainingQuantity());
        ArgumentCaptor<StockMovement> movement = ArgumentCaptor.forClass(StockMovement.class);
        verify(batches).appendMovement(movement.capture());
        assertEquals(-1, movement.getValue().changeQty());
        assertEquals(StockMovementReason.REMOVED, movement.getValue().reason());
        verify(outbox).append(any());
    }

    @Test
    void staffCannotRemoveMoreThanRemainingStock() {
        approvedStore();
        when(batches.findForUpdate(15L, 5L)).thenReturn(Optional.of(batch));

        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.adjustStock(staff, 5L, 3, "REMOVED", null));

        assertEquals("STOCK_NOT_ENOUGH", error.code());
        verify(batches, never()).save(any());
        verify(batches, never()).appendMovement(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void cancellingBatchWithBlockingReservationIsRejected() {
        approvedStore();
        when(batches.findForUpdate(15L, 5L)).thenReturn(Optional.of(batch));
        when(batches.hasBlockingReservations(5L)).thenReturn(true);

        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.cancel(staff, 5L, "Không còn hàng", false));

        assertEquals("BATCH_HAS_ACTIVE_RESERVATION", error.code());
        verify(batches, never()).save(any());
        verify(batches, never()).appendMovement(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void cancellingBatchWithoutBlockingReservationCancelsBatchAndAppendsRemovedMovement() {
        approvedStore();
        when(batches.findForUpdate(15L, 5L)).thenReturn(Optional.of(batch));
        when(batches.hasBlockingReservations(5L)).thenReturn(false);
        when(batches.save(any())).thenAnswer(call -> call.getArgument(0));

        RescueBatch cancelled = useCase.cancel(staff, 5L, "Hết nguyên liệu", false);

        assertEquals(BatchStatus.CANCELLED, cancelled.status());
        assertEquals(0, cancelled.remainingQuantity());
        ArgumentCaptor<StockMovement> movement = ArgumentCaptor.forClass(StockMovement.class);
        verify(batches).appendMovement(movement.capture());
        assertEquals(StockMovementReason.REMOVED, movement.getValue().reason());
        assertEquals(-2, movement.getValue().changeQty());
        verify(outbox, times(2)).append(any());
    }

    @Test
    void rejectsCancellingAlreadyExpiredBatch() {
        approvedStore();
        RescueBatch expired = new RescueBatch(5L, 15L, 2L, "Túi", null, null,
                BigDecimal.valueOf(100_000), BigDecimal.valueOf(50_000), 5, 0,
                now().minusHours(2), now().minusHours(1), BatchStatus.EXPIRED, now().minusDays(1), 3L, false);
        when(batches.findForUpdate(15L, 5L)).thenReturn(Optional.of(expired));

        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.cancel(staff, 5L, "Không còn hàng", false));

        assertEquals("BATCH_STATUS_CONFLICT", error.code());
        verifyNoInteractions(outbox);
    }

    @Test
    void cloningBatchCreatesNewListedInventoryAndAudit() {
        approvedStore();
        when(batches.findForClone(15L, 5L)).thenReturn(Optional.of(batch));
        when(batches.activeCategoryExists(15L, 2L)).thenReturn(true);
        when(batches.save(any())).thenAnswer(call -> {
            RescueBatch draft = call.getArgument(0);
            return new RescueBatch(6L, draft.storeId(), draft.categoryId(), draft.title(), draft.description(),
                    draft.imageUrl(), draft.originalPrice(), draft.rescuePrice(), draft.quantity(),
                    draft.remainingQuantity(), draft.pickupStart(), draft.pickupEnd(), draft.status(),
                    draft.createdAt(), draft.version(), draft.deleted());
        });
        LocalDateTime pickupStart = now().plusDays(1);
        LocalDateTime pickupEnd = pickupStart.plusHours(3);

        RescueBatch cloned = useCase.clone(staff, 5L, 7, pickupStart, pickupEnd);

        assertEquals(6L, cloned.id());
        assertEquals(7, cloned.quantity());
        assertEquals(7, cloned.remainingQuantity());
        assertEquals(BatchStatus.AVAILABLE, cloned.status());
        ArgumentCaptor<StockMovement> movement = ArgumentCaptor.forClass(StockMovement.class);
        verify(batches).appendMovement(movement.capture());
        assertEquals(StockMovementReason.LISTED, movement.getValue().reason());
        assertEquals(7, movement.getValue().changeQty());
        assertEquals(7, movement.getValue().remainingAfter());
        verify(outbox).append(any());
    }

    @Test
    void cloneRejectsPickupWindowThatHasAlreadyStarted() {
        approvedStore();
        when(batches.findForClone(15L, 5L)).thenReturn(Optional.of(batch));

        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.clone(staff, 5L, 7, now().minusMinutes(1), now().plusHours(1)));

        assertEquals("VALIDATION_ERROR", error.code());
        verify(batches, never()).save(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void expirationPassesVietnamLocalTimeToRepository() {
        LocalDateTime before = now();

        int expired = useCase.expireAvailableBatches();

        LocalDateTime after = now();
        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(batches).expireAvailableBatches(cutoff.capture());
        assertEquals(true, !cutoff.getValue().isBefore(before) && !cutoff.getValue().isAfter(after));
        assertEquals(0, expired);
    }

    @Test
    void storeBatchListSupportsStatusKeywordAndPagination() {
        approvedStore();
        PageRequest page = PageRequest.of(1, 20);
        when(batches.findByStore(15L, BatchStatus.SOLD_OUT, "túi", page)).thenReturn(Page.empty(page));

        assertEquals(0, useCase.listMine(staff, " sold_out ", " túi ", page).getTotalElements());

        verify(batches).findByStore(15L, BatchStatus.SOLD_OUT, "túi", page);
    }

    @Test
    void storeBatchListRejectsUnknownStatus() {
        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.listMine(staff, "NOT_A_STATUS", null, PageRequest.of(0, 20)));

        assertEquals("VALIDATION_ERROR", error.code());
        verifyNoInteractions(batches, projections, ownerLookup, storeStatus);
    }

    @Test
    void adminBatchListSupportsStoreStatusKeywordAndPagination() {
        PageRequest page = PageRequest.of(1, 50);
        when(batches.findAdmin(15L, BatchStatus.EXPIRED, "túi", page)).thenReturn(Page.empty(page));

        assertEquals(0, useCase.listAdmin(15L, " expired ", " túi ", page).getTotalElements());

        verify(batches).findAdmin(15L, BatchStatus.EXPIRED, "túi", page);
    }

    @Test
    void adminBatchListRejectsUnknownStatus() {
        CatalogException error = assertThrows(CatalogException.class,
                () -> useCase.listAdmin(null, "NOT_A_STATUS", null, PageRequest.of(0, 50)));

        assertEquals("VALIDATION_ERROR", error.code());
        verifyNoInteractions(batches);
    }
}
