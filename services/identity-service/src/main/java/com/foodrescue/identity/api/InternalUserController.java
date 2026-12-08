package com.foodrescue.identity.api;

import com.foodrescue.buildingblocks.http.InternalKeyVerifier;
import com.foodrescue.identity.application.usecase.IdentityService;
import com.foodrescue.identity.domain.model.UserAccount;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InternalUserController {
    private final IdentityService service;
    private final InternalKeyVerifier verifier;

    public InternalUserController(IdentityService service, @Value("${app.internal-api-key}") String key) {
        this.service = service;
        this.verifier = new InternalKeyVerifier(key);
    }

    @GetMapping("/internal/users/{id}/status")
    public UserStatus status(@RequestHeader("X-Internal-Key") String key, @PathVariable Long id) {
        verifier.verify(key);
        var user = service.find(id);
        return new UserStatus(user.id(), user.status().name(), user.role().name(), user.fullName(), user.storeId(),
                user.tokenVersion(), user.mustChangePassword());
    }

    @GetMapping("/internal/users/{id}/contact")
    public UserContact contact(@RequestHeader("X-Internal-Key") String key, @PathVariable Long id) {
        verifier.verify(key);
        var user = service.find(id);
        return new UserContact(user.id(), user.fullName(), user.phone());
    }

    @PostMapping("/internal/users/contacts")
    public UserContacts contacts(@RequestHeader("X-Internal-Key") String key,
                                 @RequestBody UserContactsRequest request) {
        verifier.verify(key);
        if (request == null || request.ids() == null || request.ids().size() > 100)
            throw new IllegalArgumentException("Danh sách khách hàng không hợp lệ");
        return new UserContacts(request.ids().stream().distinct().map(service::find)
                .map(user -> new UserContact(user.id(), user.fullName(), user.phone())).toList());
    }

    @GetMapping("/internal/users/count")
    public IdentityService.UserCounts count(@RequestHeader("X-Internal-Key") String key) {
        verifier.verify(key);
        return service.countUsers();
    }

    @PostMapping("/internal/staff")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffResponse createStaff(@RequestHeader("X-Internal-Key") String key,
                                     @Valid @RequestBody CreateStaffRequest request) {
        verifier.verify(key);
        var result = service.createStaff(request.actorId(), request.storeId(), request.email(),
                request.fullName(), request.phone());
        var user = result.user();
        return new StaffResponse(user.id(), user.email(), user.fullName(), user.phone(), user.role().name(),
                user.storeId(), user.status().name(), user.mustChangePassword(), result.temporaryPassword());
    }

    @GetMapping("/internal/staff")
    public StaffPage listStaff(@RequestHeader("X-Internal-Key") String key,
            @RequestParam Long actorId,
            @RequestParam Long storeId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        verifier.verify(key);
        var result = service.listStaff(actorId, storeId, status, keyword, page, size);
        return new StaffPage(result.content().stream().map(user -> new StaffSummary(user.id(), user.email(),
                        user.fullName(), user.phone(), user.status().name())).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @PutMapping("/internal/staff/{id}")
    public StaffSummary updateStaff(@RequestHeader("X-Internal-Key") String key,
            @PathVariable Long id, @Valid @RequestBody UpdateStaffRequest request) {
        verifier.verify(key);
        var user = service.updateStaff(request.actorId(), request.storeId(), id,
                request.email(), request.fullName(), request.phone());
        return new StaffSummary(user.id(), user.email(), user.fullName(), user.phone(), user.status().name());
    }

    @PostMapping("/internal/staff/{id}/delete")
    public StaffStatusResponse deleteStaff(@RequestHeader("X-Internal-Key") String key,
            @PathVariable Long id, @Valid @RequestBody StaffStatusRequest request) {
        verifier.verify(key);
        return StaffStatusResponse.from(service.deleteStaff(request.actorId(), request.storeId(), id));
    }

    @PostMapping("/internal/staff/{id}/lock")
    public StaffStatusResponse lockStaff(@RequestHeader("X-Internal-Key") String key,
            @PathVariable Long id, @Valid @RequestBody StaffStatusRequest request) {
        verifier.verify(key);
        return StaffStatusResponse.from(service.setStaffLocked(request.actorId(), request.storeId(), id, true));
    }

    @PostMapping("/internal/staff/{id}/unlock")
    public StaffStatusResponse unlockStaff(@RequestHeader("X-Internal-Key") String key,
            @PathVariable Long id, @Valid @RequestBody StaffStatusRequest request) {
        verifier.verify(key);
        return StaffStatusResponse.from(service.setStaffLocked(request.actorId(), request.storeId(), id, false));
    }

    public record UserStatus(Long userId, String status, String role, String fullName, Long storeId,
                             long tokenVersion, boolean mustChangePassword) {}
    public record UserContact(Long userId, String fullName, String phone) {}
    public record UserContactsRequest(java.util.List<Long> ids) {}
    public record UserContacts(java.util.List<UserContact> contacts) {}
    public record CreateStaffRequest(@NotNull @Positive Long actorId, @NotNull @Positive Long storeId,
                                     @NotBlank @Email @Size(max = 100) String email,
                                     @NotBlank @Size(max = 100) String fullName,
                                     @NotBlank @Size(max = 20) String phone) {}
    public record UpdateStaffRequest(@NotNull @Positive Long actorId, @NotNull @Positive Long storeId,
                                     @NotBlank @Email @Size(max = 100) String email,
                                     @NotBlank @Size(max = 100) String fullName,
                                     @NotBlank @Size(max = 20) String phone) {}
    public record StaffResponse(Long userId, String email, String fullName, String phone, String role,
                                Long storeId, String status, boolean mustChangePassword,
                                String temporaryPassword) {}
    public record StaffSummary(Long id, String email, String fullName, String phone, String status) {}
    public record StaffPage(java.util.List<StaffSummary> content, int page, int size,
                            long totalElements, int totalPages) {}
    public record StaffStatusRequest(@NotNull @Positive Long actorId, @NotNull @Positive Long storeId) {}
    public record StaffStatusResponse(Long userId, Long storeId, String status, long tokenVersion) {
        public static StaffStatusResponse from(UserAccount user) {
            return new StaffStatusResponse(user.id(), user.storeId(), user.status().name(), user.tokenVersion());
        }
    }
}
