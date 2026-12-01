package com.foodrescue.store.infrastructure.adapter.out.http;

import com.foodrescue.buildingblocks.http.InternalServiceClient;
import com.foodrescue.buildingblocks.http.InternalServiceException;
import com.foodrescue.store.application.port.out.IStaffIdentityPort;
import com.foodrescue.store.domain.exception.StoreException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class IdentityStaffClient implements IStaffIdentityPort {
    private final InternalServiceClient client;

    public IdentityStaffClient(@Value("${app.identity-service-url}") String identityUrl,
                               @Value("${app.internal-api-key}") String internalKey) {
        this.client = new InternalServiceClient(URI.create(identityUrl), internalKey);
    }

    @Override
    public CreatedStaff create(Long actorId, Long storeId, NewStaff staff) {
        try {
            CreatedStaff result = client.post("/internal/staff",
                    new InternalStaffRequest(actorId, storeId, staff.email(), staff.fullName(), staff.phone()),
                    UUID.randomUUID(), CreatedStaff.class);
            if (result == null) throw new StoreException(502, "IDENTITY_ERROR", "Identity không trả thông tin nhân viên");
            return result;
        } catch (InternalServiceException ex) {
            if (ex.status() == 409) {
                throw new StoreException(409, "EMAIL_EXISTS", "Email đã được sử dụng");
            }
            if (ex.status() == 400) {
                throw new StoreException(400, "VALIDATION_ERROR", "Thông tin nhân viên không hợp lệ");
            }
            if (ex.status() == 403 || ex.status() == 404) {
                throw new StoreException(403, "STAFF_CREATION_DENIED", "Không thể tạo nhân viên cho cửa hàng này");
            }
            throw new StoreException(502, "IDENTITY_ERROR", "Identity không xử lý được yêu cầu tạo nhân viên");
        } catch (RestClientException ex) {
            throw new StoreException(503, "IDENTITY_UNAVAILABLE", "Không kết nối được Identity");
        }
    }

    @Override
    public StaffPage list(Long actorId, Long storeId, String status, String keyword, int page, int size) {
        try {
            Map<String, Object> query = new LinkedHashMap<>();
            query.put("actorId", actorId);
            query.put("storeId", storeId);
            if (status != null && !status.isBlank()) query.put("status", status);
            if (keyword != null && !keyword.isBlank()) query.put("keyword", keyword);
            query.put("page", page);
            query.put("size", size);
            StaffPage result = client.get("/internal/staff", query, UUID.randomUUID(), StaffPage.class);
            if (result == null) throw new StoreException(502, "IDENTITY_ERROR", "Identity không trả danh sách nhân viên");
            return result;
        } catch (InternalServiceException ex) {
            throw identityError(ex);
        } catch (RestClientException ex) {
            throw new StoreException(503, "IDENTITY_UNAVAILABLE", "Không kết nối được Identity");
        }
    }

    @Override
    public StaffSummary update(Long actorId, Long storeId, Long staffId, UpdateStaff staff) {
        try {
            StaffSummary result = client.put("/internal/staff/" + staffId,
                    new InternalStaffRequest(actorId, storeId, staff.email(), staff.fullName(), staff.phone()),
                    UUID.randomUUID(), StaffSummary.class);
            if (result == null) throw new StoreException(502, "IDENTITY_ERROR", "Identity không trả thông tin nhân viên");
            return result;
        } catch (InternalServiceException ex) {
            if (ex.status() == 409) {
                throw new StoreException(409, "EMAIL_EXISTS", "Email đã được sử dụng");
            }
            throw identityError(ex);
        } catch (RestClientException ex) {
            throw new StoreException(503, "IDENTITY_UNAVAILABLE", "Không kết nối được Identity");
        }
    }

    @Override
    public StaffStatus setLocked(Long actorId, Long storeId, Long staffId, boolean locked) {
        return changeStatus(staffId, locked ? "/lock" : "/unlock", actorId, storeId);
    }

    @Override
    public StaffStatus delete(Long actorId, Long storeId, Long staffId) {
        return changeStatus(staffId, "/delete", actorId, storeId);
    }

    private StaffStatus changeStatus(Long staffId, String suffix, Long actorId, Long storeId) {
        try {
            StaffStatus result = client.post("/internal/staff/" + staffId + suffix,
                    new StaffStatusRequest(actorId, storeId), UUID.randomUUID(), StaffStatus.class);
            if (result == null) throw new StoreException(502, "IDENTITY_ERROR", "Identity không trả trạng thái nhân viên");
            return result;
        } catch (InternalServiceException ex) {
            throw identityError(ex);
        } catch (RestClientException ex) {
            throw new StoreException(503, "IDENTITY_UNAVAILABLE", "Không kết nối được Identity");
        }
    }

    private StoreException identityError(InternalServiceException ex) {
        if (ex.status() == 404) return new StoreException(404, "STAFF_NOT_FOUND", "Không tìm thấy nhân viên của cửa hàng");
        if (ex.status() == 403) return new StoreException(403, "FORBIDDEN", "Không có quyền quản lý nhân viên");
        if (ex.status() == 400) return new StoreException(400, "VALIDATION_ERROR", "Dữ liệu không hợp lệ");
        return new StoreException(502, "IDENTITY_ERROR", "Identity không xử lý được yêu cầu nhân viên");
    }

    private record InternalStaffRequest(Long actorId, Long storeId, String email, String fullName, String phone) {}
    private record StaffStatusRequest(Long actorId, Long storeId) {}
}
