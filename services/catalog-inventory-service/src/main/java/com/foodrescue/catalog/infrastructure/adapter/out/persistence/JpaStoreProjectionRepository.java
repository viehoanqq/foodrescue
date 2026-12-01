package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StoreProjectionEntity;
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
    public List<CatalogStore> findApproved() {
        return projections.findByStatusOrderByStoreIdAsc(StoreProjectionStatus.APPROVED)
                .stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasIncompleteProfileSnapshots() {
        return projections.hasIncompleteProfileSnapshots();
    }

    @Override
    @Transactional
    public void applyProfileSnapshotIfNewer(CatalogStore snapshot) {
        Optional<StoreProjectionEntity> found = projections.findForUpdateByStoreId(snapshot.storeId());
        if (found.isEmpty()) {
            projections.saveAndFlush(toEntity(snapshot));
            return;
        }
        StoreProjectionEntity entity = found.get();
        if (snapshot.version() < entity.getAggregateVersion()
                || snapshot.profileVersion() <= entity.getProfileVersion()) return;
        applyProfile(entity, snapshot);
        entity.setAggregateVersion(Math.max(entity.getAggregateVersion(), snapshot.version()));
        entity.setProfileVersion(snapshot.profileVersion());
        entity.setUpdatedAt(Instant.now());
        projections.saveAndFlush(entity);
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
                e.getLatitude(), e.getLongitude(), e.getAggregateVersion(), e.getName(),
                e.getDescription(), e.getPhone(), e.getAddress(), e.getImageUrl(), e.getOpenTime(),
                e.getCloseTime(), e.getRating(), e.getReviewCount(), e.getProfileVersion());
    }

    private StoreProjectionEntity toEntity(CatalogStore snapshot) {
        return new StoreProjectionEntity(snapshot.storeId(), snapshot.ownerId(),
                StoreProjectionStatus.parseRequired(snapshot.status()), snapshot.latitude(),
                snapshot.longitude(), snapshot.version(), snapshot.name(), snapshot.description(),
                snapshot.phone(), snapshot.address(), snapshot.imageUrl(), snapshot.openTime(),
                snapshot.closeTime(), snapshot.rating(), snapshot.reviewCount(), snapshot.profileVersion());
    }

    private void applyProfile(StoreProjectionEntity entity, CatalogStore snapshot) {
        entity.setOwnerId(snapshot.ownerId());
        entity.setStatus(StoreProjectionStatus.parseRequired(snapshot.status()));
        entity.setLatitude(snapshot.latitude());
        entity.setLongitude(snapshot.longitude());
        entity.setName(snapshot.name());
        entity.setDescription(snapshot.description());
        entity.setPhone(snapshot.phone());
        entity.setAddress(snapshot.address());
        entity.setImageUrl(snapshot.imageUrl());
        entity.setOpenTime(snapshot.openTime());
        entity.setCloseTime(snapshot.closeTime());
        entity.setRating(snapshot.rating());
        entity.setReviewCount(snapshot.reviewCount());
    }
}
