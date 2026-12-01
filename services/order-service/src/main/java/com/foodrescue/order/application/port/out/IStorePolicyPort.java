package com.foodrescue.order.application.port.out;

import java.math.BigDecimal;
import java.util.Optional;

public interface IStorePolicyPort {
    StoreCheckoutPolicy getPolicy(Long storeId);
    Optional<Long> findStoreIdByOwnerId(Long ownerId);
    record StoreCheckoutPolicy(Long storeId, String status, BigDecimal commissionRate) {}
}
