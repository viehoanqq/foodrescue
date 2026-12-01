package com.foodrescue.identity.infrastructure.adapter.out.persistence;

import com.foodrescue.identity.domain.model.PageResult;
import com.foodrescue.identity.domain.model.UserAccount;
import com.foodrescue.identity.domain.model.enums.UserRole;
import com.foodrescue.identity.domain.model.enums.UserStatus;
import com.foodrescue.identity.domain.repository.IUserRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.entity.UserEntity;
import java.util.Locale;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;

@Repository
public class JpaUserRepository implements IUserRepository {
    private final ISpringDataUserRepository repository;

    public JpaUserRepository(ISpringDataUserRepository repository) { this.repository = repository; }

    @Override public Optional<UserAccount> findById(Long id) { return repository.findById(id).map(this::toDomain); }
    @Override public Optional<UserAccount> findByEmail(String email) {
        return repository.findByEmailIgnoreCase(email).map(this::toDomain);
    }
    @Override public Optional<UserAccount> findByGoogleSub(String googleSub) {
        return repository.findByGoogleSub(googleSub).map(this::toDomain);
    }

    @Override public long countAll() { return repository.countByDeletedAtIsNull(); }

    @Override public long countActiveCustomers() {
        return repository.countByRoleAndStatusAndDeletedAtIsNull(UserRole.CUSTOMER, UserStatus.ACTIVE);
    }

    @Override public UserAccount save(UserAccount user) {
        UserEntity entity = user.id() == null ? new UserEntity() : repository.findById(user.id()).orElseThrow();
        entity.setRole(user.role());
        entity.setEmail(user.email());
        entity.setPasswordHash(user.passwordHash());
        entity.setFullName(user.fullName());
        entity.setPhone(user.phone());
        entity.setGoogleSub(user.googleSub());
        entity.setAddress(user.address());
        entity.setLatitude(user.latitude());
        entity.setLongitude(user.longitude());
        entity.setStoreId(user.storeId());
        entity.setStatus(user.status());
        entity.setMustChangePassword(user.mustChangePassword());
        entity.setCreatedAt(user.createdAt());
        entity.setTokenVersion(user.tokenVersion());
        entity.setDeletedAt(user.deletedAt());
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override public PageResult<UserAccount> search(UserRole role, UserStatus status, String keyword, int page, int size) {
        return queryUsers(role, null, status, keyword, page, size);
    }

    @Override
    public PageResult<UserAccount> findStaffByStoreId(Long storeId, UserStatus status, String keyword, int page, int size) {
        return queryUsers(UserRole.STORE_STAFF, storeId, status, keyword, page, size);
    }

    private PageResult<UserAccount> queryUsers(UserRole role, Long storeId, UserStatus status,
                                               String keyword, int page, int size) {
        Specification<UserEntity> spec = (root, query, cb) -> cb.isNull(root.get("deletedAt"));
        if (role != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("role"), role));
        if (storeId != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("storeId"), storeId));
        if (status != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("status"), status));
        if (keyword != null && !keyword.isBlank()) {
            String escaped = keyword.trim().toLowerCase(Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            String value = "%" + escaped + "%";
            spec = spec.and((r, q, cb) -> cb.or(
                    cb.like(cb.lower(r.get("email")), value, '\\'),
                    cb.like(cb.lower(r.get("fullName")), value, '\\'),
                    cb.like(cb.lower(r.get("phone")), value, '\\')));
        }
        Page<UserAccount> found = repository.findAll(spec,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"))).map(this::toDomain);
        return new PageResult<>(found.getContent(), page, size, found.getTotalElements(), found.getTotalPages());
    }

    private UserAccount toDomain(UserEntity e) {
        return new UserAccount(e.getId(), e.getEmail(), e.getPasswordHash(), e.getFullName(), e.getPhone(),
                e.getRole(), e.getStoreId(), e.getStatus(), Boolean.TRUE.equals(e.getMustChangePassword()),
                e.getCreatedAt(), e.getTokenVersion() == null ? 0 : e.getTokenVersion(),
                e.getAddress(), e.getLatitude(), e.getLongitude(), e.getGoogleSub(), e.getDeletedAt());
    }
}
