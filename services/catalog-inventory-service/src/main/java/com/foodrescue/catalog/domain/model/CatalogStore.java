package com.foodrescue.catalog.domain.model;

import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;
import java.time.LocalTime;

/** Store snapshot projected from Store events or fetched through an internal lookup. */
public record CatalogStore(Long storeId, Long ownerId, String status, BigDecimal latitude,
        BigDecimal longitude, long version, String name, String description, String phone, String address,
        String imageUrl, LocalTime openTime, LocalTime closeTime, BigDecimal rating, long reviewCount,
        long profileVersion) {
    public CatalogStore(Long storeId, Long ownerId, String status, BigDecimal latitude,
            BigDecimal longitude, long version) {
        this(storeId, ownerId, status, latitude, longitude, version, null, null, null, null, null,
                null, null, BigDecimal.ZERO, 0, 0);
    }

    public CatalogStore(Long storeId, Long ownerId, String status, long version) {
        this(storeId, ownerId, status, null, null, version);
    }

    public boolean approved() {
        return StoreProjectionStatus.APPROVED.name().equals(status);
    }
}
