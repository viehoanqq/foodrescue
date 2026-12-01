package com.foodrescue.catalog.domain.model;

import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;

/** Store snapshot projected from Store events or fetched through an internal lookup. */
public record CatalogStore(Long storeId, Long ownerId, String status, BigDecimal latitude,
        BigDecimal longitude, long version) {
    public CatalogStore(Long storeId, Long ownerId, String status, long version) {
        this(storeId, ownerId, status, null, null, version);
    }

    public boolean approved() {
        return StoreProjectionStatus.APPROVED.name().equals(status);
    }
}
