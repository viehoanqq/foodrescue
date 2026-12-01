package com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity;

import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

/** Bản chiếu trạng thái cửa hàng nhận từ Store; store_id/owner_id là tham chiếu, không FK xuyên DB. */
@Entity
@Table(name = "store_status_projection")
public class StoreProjectionEntity {
    public StoreProjectionEntity() {}

    public StoreProjectionEntity(Long storeId, Long ownerId, StoreProjectionStatus status, Long aggregateVersion) {
        this(storeId, ownerId, status, null, null, aggregateVersion);
    }

    public StoreProjectionEntity(Long storeId, Long ownerId, StoreProjectionStatus status,
            BigDecimal latitude, BigDecimal longitude, Long aggregateVersion) {
        this.storeId = storeId;
        this.ownerId = ownerId;
        this.status = status;
        this.latitude = latitude;
        this.longitude = longitude;
        this.aggregateVersion = aggregateVersion;
        this.updatedAt = Instant.now();
    }

    @Id
    @Column(name = "store_id", nullable = false)
    private Long storeId;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private StoreProjectionStatus status;

    @Column(name = "latitude", precision = 10, scale = 8)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 11, scale = 8)
    private BigDecimal longitude;

    @Column(name = "aggregate_version", nullable = false)
    private Long aggregateVersion;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getStoreId() { return storeId; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public StoreProjectionStatus getStatus() { return status; }
    public void setStatus(StoreProjectionStatus status) { this.status = status; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public Long getAggregateVersion() { return aggregateVersion; }
    public void setAggregateVersion(Long aggregateVersion) { this.aggregateVersion = aggregateVersion; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
