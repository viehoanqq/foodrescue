package com.foodrescue.store.application.port.out;

public interface IStaffIdentityPort {
    CreatedStaff create(Long actorId, Long storeId, NewStaff staff);
    StaffPage list(Long actorId, Long storeId, String status, String keyword, int page, int size);
    default StaffPage list(Long actorId, Long storeId, int page, int size) {
        return list(actorId, storeId, null, null, page, size);
    }
    StaffSummary update(Long actorId, Long storeId, Long staffId, UpdateStaff staff);
    StaffStatus setLocked(Long actorId, Long storeId, Long staffId, boolean locked);
    StaffStatus delete(Long actorId, Long storeId, Long staffId);

    record NewStaff(String email, String fullName, String phone) {}
    record UpdateStaff(String email, String fullName, String phone) {}

    record CreatedStaff(Long userId, String email, String fullName, String phone, String role,
                        Long storeId, String status, boolean mustChangePassword,
                        String temporaryPassword) {}
    record StaffSummary(Long id, String email, String fullName, String phone, String status) {}
    record StaffPage(java.util.List<StaffSummary> content, int page, int size,
                     long totalElements, int totalPages) {}
    record StaffStatus(Long userId, Long storeId, String status, long tokenVersion) {}
}
