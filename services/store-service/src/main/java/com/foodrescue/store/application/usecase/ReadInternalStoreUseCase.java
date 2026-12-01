package com.foodrescue.store.application.usecase;

import com.foodrescue.store.application.port.out.IInternalStoreRepository;
import com.foodrescue.store.application.port.out.IStoreRepository;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.StoreInternalView;
import com.foodrescue.store.domain.model.StoreView;

public class ReadInternalStoreUseCase {
    private final IInternalStoreRepository stores;
    private final IStoreRepository storeProfiles;

    public ReadInternalStoreUseCase(IInternalStoreRepository stores, IStoreRepository storeProfiles) {
        this.stores = stores;
        this.storeProfiles = storeProfiles;
    }

    public StoreInternalView.CheckoutPolicy checkoutPolicy(Long storeId) {
        validatePositiveId(storeId, "INVALID_STORE_ID", "Mã cửa hàng không hợp lệ");
        return stores.findCheckoutPolicy(storeId)
                .orElseThrow(() -> new StoreException(404, "STORE_NOT_FOUND", "Không tìm thấy cửa hàng"));
    }

    public StoreInternalView.PayoutAccount payoutAccount(Long storeId) {
        validatePositiveId(storeId, "INVALID_STORE_ID", "Mã cửa hàng không hợp lệ");
        return stores.findPayoutAccount(storeId)
                .orElseThrow(() -> new StoreException(404, "STORE_NOT_FOUND", "Không tìm thấy cửa hàng"));
    }

    public StoreInternalView.OwnerStore byOwner(Long ownerId) {
        validatePositiveId(ownerId, "INVALID_OWNER_ID", "Mã chủ cửa hàng không hợp lệ");
        return stores.findByOwnerId(ownerId)
                .orElseThrow(() -> new StoreException(404, "STORE_NOT_FOUND", "Không tìm thấy cửa hàng"));
    }

    public StoreInternalView.Counts count() {
        return stores.countByStatus();
    }

    public StoreView.ProjectionPage projectionSnapshots(int page, int size) {
        if (page < 0 || size < 1 || size > 100)
            throw new StoreException(400, "INVALID_PAGINATION", "Trang hoặc kích thước trang không hợp lệ");
        return storeProfiles.findProjectionSnapshots(page, size);
    }

    private void validatePositiveId(Long id, String code, String message) {
        if (id == null || id <= 0)
            throw new StoreException(400, code, message);
    }
}
