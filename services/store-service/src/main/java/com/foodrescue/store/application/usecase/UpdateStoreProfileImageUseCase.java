package com.foodrescue.store.application.usecase;

import com.foodrescue.store.application.port.out.IImageStorage;
import com.foodrescue.store.application.port.out.IImageStorage.Upload;
import com.foodrescue.store.application.port.out.IStoreRepository;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.StoreView;
import com.foodrescue.store.domain.model.enums.StoreStatus;

public class UpdateStoreProfileImageUseCase {
    private final IStoreRepository stores;
    private final IImageStorage images;

    public UpdateStoreProfileImageUseCase(IStoreRepository stores, IImageStorage images) {
        this.stores = stores;
        this.images = images;
    }

    public StoreView.Profile execute(Long ownerId, Upload image) {
        if (image == null || image.isEmpty())
            throw new StoreException(400, "FILE_REQUIRED", "Chọn ảnh cửa hàng để tải lên");

        StoreView.Profile current = stores.findProfileByOwnerId(ownerId)
                .orElseThrow(() -> new StoreException(404, "STORE_NOT_FOUND", "Bạn chưa có cửa hàng"));
        StoreStatus status;
        try {
            status = StoreStatus.fromNullable(current.status()).orElse(null);
        } catch (IllegalArgumentException ex) {
            status = null;
        }
        if (status == null || !status.isProfileEditable())
            throw new StoreException(409, "STORE_NOT_EDITABLE", "Cửa hàng chưa thể chỉnh sửa hồ sơ");

        String nextImage = images.saveImage(image);
        try {
            StoreView.Profile updated = stores.updateProfileImage(ownerId, nextImage);
            images.delete(current.imageUrl());
            return updated;
        } catch (RuntimeException failure) {
            images.delete(nextImage);
            throw failure;
        }
    }
}
