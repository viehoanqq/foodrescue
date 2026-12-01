package com.foodrescue.catalog.application.usecase;

import com.foodrescue.catalog.application.port.out.IStoreOwnerLookupPort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.application.port.out.IStoreStatusPort;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.Actor;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CatalogStoreAccess {
    private final IStoreProjectionRepository projections;
    private final IStoreOwnerLookupPort owners;
    private final IStoreStatusPort statuses;

    public CatalogStoreAccess(IStoreProjectionRepository projections, IStoreOwnerLookupPort owners,
                              IStoreStatusPort statuses) {
        this.projections = projections;
        this.owners = owners;
        this.statuses = statuses;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Long requireManagedStoreId(Actor actor) {
        long storeId;
        if ("STORE_STAFF".equals(actor.role())) {
            if (actor.storeId() == null) {
                throw CatalogException.forbidden("STORE_NOT_ASSIGNED", "Tài khoản chưa thuộc cửa hàng nào");
            }
            if (actor.storeId() < 1) {
                throw storeNotApproved();
            }
            storeId = actor.storeId();
        } else if ("STORE_OWNER".equals(actor.role())) {
            storeId = projections.findByOwnerId(actor.userId())
                    .or(() -> lookupAndCacheOwnerStore(actor.userId()))
                    .orElseThrow(() -> CatalogException.forbidden(
                            "STORE_NOT_FOUND", "Tài khoản chưa có cửa hàng được duyệt"))
                    .storeId();
        } else {
            throw CatalogException.forbidden("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này");
        }
        CatalogStore current = statuses.findByStoreId(storeId).orElseThrow(this::storeNotApproved);
        syncKnownProjection(current);
        if (!current.approved()) throw storeNotApproved();
        return current.storeId();
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Long requireApprovedStoreId(Long storeId) {
        if (storeId == null || storeId < 1) {
            throw CatalogException.badRequest("VALIDATION_ERROR", "storeId phải lớn hơn 0");
        }
        CatalogStore current = projections.findByStoreId(storeId)
                .or(() -> statuses.findByStoreId(storeId))
                .filter(CatalogStore::approved)
                .orElseThrow(() -> CatalogException.notFound("STORE_NOT_FOUND", "Không tìm thấy cửa hàng"));
        return current.storeId();
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void requireExistingStore(Long storeId) {
        projections.findByStoreId(storeId)
                .or(() -> statuses.findByStoreId(storeId))
                .orElseThrow(() -> CatalogException.notFound("STORE_NOT_FOUND", "Không tìm thấy cửa hàng"));
    }

    private Optional<CatalogStore> lookupAndCacheOwnerStore(Long ownerId) {
        Optional<CatalogStore> fetched = owners.findByOwnerId(ownerId);
        fetched.ifPresent(store -> {
            if (store.storeId() != null && store.storeId() > 0 && ownerId != null && ownerId > 0
                    && store.version() > 0) {
                StoreProjectionStatus.tryParse(store.status()).ifPresent(status -> {
                    try {
                        projections.applyIfNewer(new StoreStatusChange(
                                store.storeId(), ownerId, status, store.version()));
                    } catch (DataIntegrityViolationException ignored) {
                        // Concurrent backfill or unique constraint race; projection will converge via event.
                    }
                });
            }
        });
        return fetched;
    }

    private void syncKnownProjection(CatalogStore current) {
        if (current.storeId() == null || current.storeId() < 1 || current.version() < 1) return;
        StoreProjectionStatus.tryParse(current.status()).ifPresent(status ->
                projections.findByStoreId(current.storeId()).ifPresent(existing -> {
                    if (existing.ownerId() != null && existing.ownerId() > 0
                            && current.version() > existing.version()) {
                        projections.applyIfNewer(new StoreStatusChange(
                                current.storeId(), existing.ownerId(), status, current.version()));
                    }
                }));
    }

    private CatalogException storeNotApproved() {
        return CatalogException.forbidden("STORE_NOT_APPROVED", "Cửa hàng chưa được duyệt hoặc đang bị khóa");
    }
}
