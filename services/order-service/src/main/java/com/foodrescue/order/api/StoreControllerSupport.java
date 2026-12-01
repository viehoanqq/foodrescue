package com.foodrescue.order.api;

import com.foodrescue.buildingblocks.security.AuthenticatedUser;
import com.foodrescue.order.application.port.out.IStorePolicyPort;
import com.foodrescue.order.domain.exception.OrderException;

final class StoreControllerSupport {
    private StoreControllerSupport() {}

    static Long resolveStoreId(AuthenticatedUser user, IStorePolicyPort stores) {
        if (user.storeId() != null) {
            return user.storeId();
        }
        if ("STORE_OWNER".equals(user.role())) {
            return stores.findStoreIdByOwnerId(user.id())
                    .orElseThrow(() -> OrderException.forbidden("Tài khoản chưa liên kết cửa hàng nào"));
        }
        throw OrderException.forbidden("Tài khoản chưa thuộc cửa hàng nào");
    }
}
