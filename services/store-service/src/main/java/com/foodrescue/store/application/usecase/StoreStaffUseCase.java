package com.foodrescue.store.application.usecase;

import com.foodrescue.store.application.port.out.IStaffIdentityPort;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.CreatedStaff;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.NewStaff;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.StaffPage;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.StaffStatus;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.StaffSummary;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.UpdateStaff;
import com.foodrescue.store.application.port.out.IStoreRepository;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.OwnedStore;
import java.util.Locale;
import java.util.Set;

public class StoreStaffUseCase {
    private static final Set<String> VALID_STAFF_STATUSES = Set.of("ACTIVE", "LOCKED");

    private final IStoreRepository stores;
    private final IStaffIdentityPort identity;

    public StoreStaffUseCase(IStoreRepository stores, IStaffIdentityPort identity) {
        this.stores = stores;
        this.identity = identity;
    }

    public CreatedStaff execute(Long ownerId, NewStaff staff) {
        return identity.create(ownerId, verifiedStore(ownerId).id(), staff);
    }

    public StaffPage list(Long ownerId, int page, int size) {
        return list(ownerId, null, null, page, size);
    }

    public StaffPage list(Long ownerId, String status, String keyword, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new StoreException(400, "INVALID_PAGINATION", "Phân trang không hợp lệ");
        }
        String normalizedStatus = null;
        if (status != null && !status.isBlank()) {
            normalizedStatus = status.trim().toUpperCase(Locale.ROOT);
            if (!VALID_STAFF_STATUSES.contains(normalizedStatus)) {
                throw new StoreException(400, "VALIDATION_ERROR", "Trạng thái nhân viên không hợp lệ");
            }
        }
        String normalizedKeyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        if (normalizedKeyword != null && normalizedKeyword.length() > 100) {
            throw new StoreException(400, "VALIDATION_ERROR", "Từ khóa tìm kiếm tối đa 100 ký tự");
        }
        return identity.list(ownerId, verifiedStore(ownerId).id(), normalizedStatus, normalizedKeyword, page, size);
    }

    public StaffSummary update(Long ownerId, Long staffId, UpdateStaff staff) {
        requireValidStaffId(staffId);
        return identity.update(ownerId, verifiedStore(ownerId).id(), staffId, staff);
    }

    public StaffStatus setLocked(Long ownerId, Long staffId, boolean locked) {
        requireValidStaffId(staffId);
        return identity.setLocked(ownerId, verifiedStore(ownerId).id(), staffId, locked);
    }

    public StaffStatus delete(Long ownerId, Long staffId) {
        requireValidStaffId(staffId);
        return identity.delete(ownerId, verifiedStore(ownerId).id(), staffId);
    }

    private static void requireValidStaffId(Long staffId) {
        if (staffId == null || staffId <= 0) {
            throw new StoreException(400, "INVALID_STAFF_ID", "Mã nhân viên không hợp lệ");
        }
    }

    private OwnedStore verifiedStore(Long ownerId) {
        var store = stores.findByOwnerId(ownerId)
                .orElseThrow(() -> new StoreException(404, "STORE_NOT_FOUND", "Bạn chưa có cửa hàng"));
        if (!ownerId.equals(store.ownerId())) {
            throw new StoreException(403, "STORE_OWNER_MISMATCH", "Bạn không sở hữu cửa hàng này");
        }
        if (!store.isApproved()) {
            throw new StoreException(403, "STORE_NOT_APPROVED", "Cửa hàng chưa được duyệt để quản lý nhân viên");
        }
        return store;
    }
}
