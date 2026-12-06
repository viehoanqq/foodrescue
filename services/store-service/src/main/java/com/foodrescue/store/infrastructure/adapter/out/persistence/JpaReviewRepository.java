package com.foodrescue.store.infrastructure.adapter.out.persistence;

import com.foodrescue.store.application.port.out.IReviewRepository;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.ReviewView;
import com.foodrescue.store.domain.model.enums.StoreStatus;
import com.foodrescue.store.infrastructure.adapter.out.persistence.entity.ReviewEntity;
import com.foodrescue.store.infrastructure.adapter.out.persistence.entity.StoreEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaReviewRepository implements IReviewRepository {
    private final IJpaReviewRepository reviews;
    private final IJpaStoreRepository stores;
    private final StoreProfileEventPublisher profileEvents;

    public JpaReviewRepository(IJpaReviewRepository reviews, IJpaStoreRepository stores,
            StoreProfileEventPublisher profileEvents) {
        this.reviews = reviews;
        this.stores = stores;
        this.profileEvents = profileEvents;
    }

    @Override
    @Transactional
    public ReviewView.Item save(Long storeId, Long customerId, String customerName, ReviewView.Create review) {
        StoreEntity store = stores.findLockedById(storeId).orElseThrow(() ->
                new StoreException(404, "STORE_NOT_FOUND", "Không tìm thấy cửa hàng"));
        if (store.getStatus() != StoreStatus.APPROVED) {
            throw new StoreException(404, "STORE_NOT_FOUND", "Không tìm thấy cửa hàng");
        }
        ReviewEntity entity = new ReviewEntity();
        entity.setStoreId(storeId);
        entity.setCustomerId(customerId);
        entity.setCustomerName(customerName);
        entity.setOrderId(review.orderId());
        entity.setRating(review.rating().byteValue());
        entity.setComment(review.comment());
        entity.setCreatedAt(LocalDateTime.now());
        ReviewEntity saved;
        try {
            saved = reviews.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new StoreException(409, "REVIEW_EXISTS", "Đơn hàng này đã được đánh giá");
        }
        store.setAggregateVersion(store.getAggregateVersion() + 1);
        stores.saveAndFlush(store);
        profileEvents.publishSnapshot(store, customerId, java.util.UUID.randomUUID());
        return item(saved);
    }

    @Override
    public ReviewView.Page findByStoreId(Long storeId, int page, int size) {
        var result = reviews.findByStoreId(storeId, PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        Double average = reviews.averageRating(storeId);
        return new ReviewView.Page(result.map(this::item).getContent(),
                average == null ? BigDecimal.ZERO : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP),
                page, size, result.getTotalElements(), result.getTotalPages());
    }

    private ReviewView.Item item(ReviewEntity e) {
        return new ReviewView.Item(e.getId(), e.getOrderId(), e.getCustomerName(), e.getRating().intValue(),
                e.getComment(), e.getCreatedAt());
    }
}
