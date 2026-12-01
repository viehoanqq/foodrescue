package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StoreProjectionEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaStoreProjectionRepository implements IStoreProjectionRepository {
    private final ISpringDataStoreProjectionRepository projections;

    public JpaStoreProjectionRepository(ISpringDataStoreProjectionRepository projections) {
        this.projections = projections;
    }

    @Override
    public Optional<CatalogStore> findByStoreId(Long storeId) {
        return projections.findById(storeId).map(this::toDomain);
    }

    @Override
    public Optional<CatalogStore> findByOwnerId(Long ownerId) {
        return projections.findByOwnerId(ownerId).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CatalogStore> findApprovedByStoreIds(Collection<Long> storeIds) {
        if (storeIds == null || storeIds.isEmpty()) return List.of();
        return projections.findByStoreIdInAndStatus(storeIds, StoreProjectionStatus.APPROVED)
                .stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasApprovedMissingCoordinates() {
        return projections.hasMissingCoordinates(StoreProjectionStatus.APPROVED);
    }

    @Override
    @Transactional
    public void backfillCoordinatesIfMissing(Long storeId, BigDecimal latitude, BigDecimal longitude) {
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException("Store coordinates are required for projection backfill");
        }
        projections.findForUpdateByStoreId(storeId).ifPresent(entity -> {
            if (entity.getStatus() == StoreProjectionStatus.APPROVED
                    && (entity.getLatitude() == null || entity.getLongitude() == null)) {
                entity.setLatitude(latitude);
                entity.setLongitude(longitude);
                entity.setUpdatedAt(Instant.now());
                projections.saveAndFlush(entity);
            }
        });
    }

    @Override
    @Transactional
    public boolean applyIfNewer(StoreStatusChange change) {
        Optional<StoreProjectionEntity> found = projections.findForUpdateByStoreId(change.storeId());
        if (found.isEmpty()) {
            projections.saveAndFlush(new StoreProjectionEntity(change.storeId(), change.ownerId(),
                    change.status(), change.latitude(), change.longitude(), change.version()));
            return true;
        }
        StoreProjectionEntity entity = found.get();
        if (change.version() <= entity.getAggregateVersion()) return false; // event cũ/đến muộn
        entity.setOwnerId(change.ownerId());
        entity.setStatus(change.status());
        if (change.latitude() != null) {
            entity.setLatitude(change.latitude());
            entity.setLongitude(change.longitude());
        }
        entity.setAggregateVersion(change.version());
        entity.setUpdatedAt(Instant.now());
        projections.saveAndFlush(entity);
        return true;
    }

    private CatalogStore toDomain(StoreProjectionEntity e) {
        return new CatalogStore(e.getStoreId(), e.getOwnerId(),
                e.getStatus() != null ? e.getStatus().name() : null,
                e.getLatitude(), e.getLongitude(), e.getAggregateVersion());
    }
}
