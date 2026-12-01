package com.foodrescue.catalog.infrastructure.scheduling;

import com.foodrescue.catalog.application.port.out.IStoreProjectionSourcePort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.model.StoreProjectionPage;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class StoreProjectionBackfillScheduler {
    private final IStoreProjectionRepository projections;
    private final IStoreProjectionSourcePort stores;
    private boolean initialBackfillComplete;

    public StoreProjectionBackfillScheduler(IStoreProjectionRepository projections, IStoreProjectionSourcePort stores) {
        this.projections = projections;
        this.stores = stores;
    }

    @Scheduled(fixedDelayString = "${catalog.store-projection-backfill.poll-ms:60000}",
            initialDelayString = "${catalog.store-projection-backfill.initial-delay-ms:10000}")
    public synchronized void backfillMissingSnapshots() {
        if (initialBackfillComplete && !projections.hasIncompleteProfileSnapshots()) return;
        int page = 0;
        StoreProjectionPage result;
        do {
            result = stores.findSnapshots(page, 100);
            result.content().forEach(projections::applyProfileSnapshotIfNewer);
            page++;
        } while (page < result.totalPages());
        initialBackfillComplete = true;
    }
}
