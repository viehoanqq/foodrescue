package com.foodrescue.catalog.domain.model;

import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;

/** Full Store snapshot applied to the Catalog projection from Store events. */
public record StoreStatusChange(long storeId, long ownerId, StoreProjectionStatus status,
        BigDecimal latitude, BigDecimal longitude, long version) {
    public StoreStatusChange(long storeId, long ownerId, StoreProjectionStatus status, long version) {
        this(storeId, ownerId, status, null, null, version);
    }

    public StoreStatusChange {
        if (storeId <= 0 || ownerId <= 0 || version <= 0 || status == null) {
            throw new IllegalArgumentException("Invalid store status change");
        }
        if ((latitude == null) != (longitude == null)
                || latitude != null && (latitude.compareTo(BigDecimal.valueOf(-90)) < 0
                        || latitude.compareTo(BigDecimal.valueOf(90)) > 0
                        || longitude.compareTo(BigDecimal.valueOf(-180)) < 0
                        || longitude.compareTo(BigDecimal.valueOf(180)) > 0)) {
            throw new IllegalArgumentException("Invalid store coordinates");
        }
    }
}
