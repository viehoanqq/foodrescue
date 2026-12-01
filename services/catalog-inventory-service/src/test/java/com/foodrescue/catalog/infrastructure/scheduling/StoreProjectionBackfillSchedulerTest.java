package com.foodrescue.catalog.infrastructure.scheduling;

import static org.mockito.Mockito.*;

import com.foodrescue.catalog.application.port.out.IStoreDirectoryPort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.model.CatalogStoreSummary;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class StoreProjectionBackfillSchedulerTest {
    private final IStoreProjectionRepository projections = mock(IStoreProjectionRepository.class);
    private final IStoreDirectoryPort stores = mock(IStoreDirectoryPort.class);
    private final StoreProjectionBackfillScheduler scheduler =
            new StoreProjectionBackfillScheduler(projections, stores);

    @Test
    void skipsStoreLookupWhenNoApprovedCoordinatesAreMissing() {
        when(projections.hasApprovedMissingCoordinates()).thenReturn(false);

        scheduler.backfillMissingCoordinates();

        verifyNoInteractions(stores);
    }

    @Test
    void backfillsCoordinatesForApprovedStores() {
        when(projections.hasApprovedMissingCoordinates()).thenReturn(true);
        when(stores.findApprovedStores(null, null, null)).thenReturn(List.of(
                new CatalogStoreSummary(15L, "Store A", null, null, null, null,
                        BigDecimal.TEN, BigDecimal.valueOf(106), null, 0, null, null, null)));

        scheduler.backfillMissingCoordinates();

        verify(projections).backfillCoordinatesIfMissing(15L, BigDecimal.TEN, BigDecimal.valueOf(106));
    }
}
