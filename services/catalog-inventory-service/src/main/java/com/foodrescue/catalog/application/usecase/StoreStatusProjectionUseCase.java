package com.foodrescue.catalog.application.usecase;

import com.foodrescue.catalog.application.port.out.IInboxPort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.CatalogStore;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Applies Store snapshots idempotently; the Inbox marker and projection share one transaction. */
@Service
public class StoreStatusProjectionUseCase {
    public static final String CONSUMER_NAME = "catalog.store-status";

    private final IInboxPort inbox;
    private final IStoreProjectionRepository projection;

    public StoreStatusProjectionUseCase(IInboxPort inbox, IStoreProjectionRepository projection) {
        this.inbox = inbox;
        this.projection = projection;
    }

    @Transactional
    public void apply(UUID eventId, StoreStatusChange change) {
        if (!inbox.markProcessed(CONSUMER_NAME, eventId)) return;
        projection.applyIfNewer(change);
    }

    @Transactional
    public void applyProfile(UUID eventId, CatalogStore snapshot) {
        if (!inbox.markProcessed(CONSUMER_NAME, eventId)) return;
        projection.applyProfileSnapshotIfNewer(snapshot);
    }
}
