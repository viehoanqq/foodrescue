package com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity;

import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;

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

    public StoreProjectionEntity(Long storeId, Long ownerId, StoreProjectionStatus status,
            BigDecimal latitude, BigDecimal longitude, Long aggregateVersion, String name,
            String description, String phone, String address, String imageUrl, LocalTime openTime,
            LocalTime closeTime, BigDecimal rating, Long reviewCount, Long profileVersion) {
        this(storeId, ownerId, status, latitude, longitude, aggregateVersion);
        this.name = name;
        this.description = description;
        this.phone = phone;
        this.address = address;
        this.imageUrl = imageUrl;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.rating = rating;
        this.reviewCount = reviewCount;
        this.profileVersion = profileVersion;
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

    @Column(name = "store_name", length = 200)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "address", columnDefinition = "text")
    private String address;

    @Column(name = "image_url", columnDefinition = "text")
    private String imageUrl;

    @Column(name = "open_time")
    private LocalTime openTime;

    @Column(name = "close_time")
    private LocalTime closeTime;

    @Column(name = "rating", precision = 3, scale = 2, nullable = false)
    private BigDecimal rating = BigDecimal.ZERO;

    @Column(name = "review_count", nullable = false)
    private Long reviewCount = 0L;

    @Column(name = "profile_version", nullable = false)
    private Long profileVersion = 0L;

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
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public LocalTime getOpenTime() { return openTime; }
    public void setOpenTime(LocalTime openTime) { this.openTime = openTime; }
    public LocalTime getCloseTime() { return closeTime; }
    public void setCloseTime(LocalTime closeTime) { this.closeTime = closeTime; }
    public BigDecimal getRating() { return rating; }
    public void setRating(BigDecimal rating) { this.rating = rating; }
    public Long getReviewCount() { return reviewCount; }
    public void setReviewCount(Long reviewCount) { this.reviewCount = reviewCount; }
    public Long getProfileVersion() { return profileVersion; }
    public void setProfileVersion(Long profileVersion) { this.profileVersion = profileVersion; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
