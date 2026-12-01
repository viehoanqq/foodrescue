package com.foodrescue.store.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;

public record StoreProjectionSnapshot(
        Long storeId,
        Long ownerId,
        String status,
        String name,
        String description,
        String phone,
        String address,
        String imageUrl,
        BigDecimal latitude,
        BigDecimal longitude,
        LocalTime openTime,
        LocalTime closeTime,
        BigDecimal rating,
        long reviewCount,
        long version,
        Instant changedAt) {}
