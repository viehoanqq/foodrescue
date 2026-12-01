package com.foodrescue.catalog.application.port.out;

import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IStoreProjectionRepository {
    Optional<CatalogStore> findByStoreId(Long storeId);

    Optional<CatalogStore> findByOwnerId(Long ownerId);

    List<CatalogStore> findApprovedByStoreIds(Collection<Long> storeIds);

    boolean hasApprovedMissingCoordinates();

    void backfillCoordinatesIfMissing(Long storeId, BigDecimal latitude, BigDecimal longitude);

    /** Chỉ ghi khi version mới hơn bản đang lưu; trả true nếu có thay đổi. */
    boolean applyIfNewer(StoreStatusChange change);
}
