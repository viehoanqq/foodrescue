package com.foodrescue.catalog.infrastructure.scheduling;

import static org.mockito.Mockito.*;

import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.application.port.out.IStoreProjectionSourcePort;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreProjectionPage;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class StoreProjectionBackfillSchedulerTest {
    private final IStoreProjectionRepository projections = mock(IStoreProjectionRepository.class);
    private final IStoreProjectionSourcePort stores = mock(IStoreProjectionSourcePort.class);
    private final StoreProjectionBackfillScheduler scheduler =
            new StoreProjectionBackfillScheduler(projections, stores);

    @Test
    void initialBackfillRunsEvenWhenTheProjectionTableIsEmpty() {
        CatalogStore snapshot = new CatalogStore(15L, 7L, "APPROVED", BigDecimal.TEN,
                BigDecimal.valueOf(106), 4, "Store A", null, "0900000000", "Address",
                null, null, null, BigDecimal.valueOf(4.5), 2, 4);
        when(projections.hasIncompleteProfileSnapshots()).thenReturn(false);
        when(stores.findSnapshots(0, 100)).thenReturn(new StoreProjectionPage(
                List.of(snapshot), 0, 100, 1, 1));

        scheduler.backfillMissingSnapshots();
        scheduler.backfillMissingSnapshots();

        verify(projections).applyProfileSnapshotIfNewer(snapshot);
        verify(stores, times(1)).findSnapshots(0, 100);
    }

    @Test
    void backfillsFullSnapshotsFromAllStorePagesWhenLocalProjectionIsIncomplete() {
        CatalogStore snapshot = new CatalogStore(15L, 7L, "APPROVED", BigDecimal.TEN,
                BigDecimal.valueOf(106), 4, "Store A", null, "0900000000", "Address",
                null, null, null, BigDecimal.valueOf(4.5), 2, 4);
        when(projections.hasIncompleteProfileSnapshots()).thenReturn(true);
        when(stores.findSnapshots(0, 100)).thenReturn(new StoreProjectionPage(
                List.of(snapshot), 0, 100, 1, 1));

        scheduler.backfillMissingSnapshots();

        verify(projections).applyProfileSnapshotIfNewer(snapshot);
        verify(stores).findSnapshots(0, 100);
    }
}
