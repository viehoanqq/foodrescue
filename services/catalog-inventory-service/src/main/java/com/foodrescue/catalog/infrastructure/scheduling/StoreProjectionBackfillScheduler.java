package com.foodrescue.catalog.infrastructure.scheduling;

import com.foodrescue.catalog.application.port.out.IStoreDirectoryPort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StoreProjectionBackfillScheduler {
    private final IStoreProjectionRepository projections;
    private final IStoreDirectoryPort stores;

    public StoreProjectionBackfillScheduler(IStoreProjectionRepository projections, IStoreDirectoryPort stores) {
        this.projections = projections;
        this.stores = stores;
    }

    @Scheduled(fixedDelayString = "${catalog.store-projection-backfill.poll-ms:60000}",
            initialDelayString = "${catalog.store-projection-backfill.initial-delay-ms:10000}")
    public void backfillMissingCoordinates() {
        if (!projections.hasApprovedMissingCoordinates()) return;
        stores.findApprovedStores(null, null, null).forEach(store ->
                projections.backfillCoordinatesIfMissing(store.id(), store.latitude(), store.longitude()));
    }
}
