package com.foodrescue.store.application.usecase;

import com.foodrescue.store.application.port.out.IOrderEligibilityPort;
import com.foodrescue.store.application.port.out.IReviewRepository;
import com.foodrescue.store.application.port.out.IStoreRepository;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.ReviewView;
import java.util.Locale;

public class StoreReviewUseCase {
    private final IStoreRepository stores;
    private final IReviewRepository reviews;
    private final IOrderEligibilityPort orders;

    public StoreReviewUseCase(IStoreRepository stores, IReviewRepository reviews, IOrderEligibilityPort orders) {
        this.stores = stores;
        this.reviews = reviews;
        this.orders = orders;
    }

    public ReviewView.Item create(Long storeId, Long customerId, String customerName, ReviewView.Create request) {
        if (request == null || (request.orderId() == null && blank(request.orderCode()))
                || (request.orderId() != null && request.orderId() <= 0)
                || (request.orderId() != null && !blank(request.orderCode()))
                || request.rating() == null || request.rating() < 1 || request.rating() > 5)
            throw new StoreException(400, "INVALID_REVIEW", "Mã đơn hoặc số sao không hợp lệ");
        if (customerName == null || customerName.isBlank() || customerName.length() > 100)
            throw new StoreException(400, "INVALID_REVIEWER", "Tên người đánh giá không hợp lệ");
        if (request.comment() != null && request.comment().length() > 2000)
            throw new StoreException(400, "INVALID_REVIEW", "Nhận xét không được quá 2000 ký tự");
        requireApproved(storeId);
        String orderCode = request.orderCode() == null ? null : request.orderCode().trim().toUpperCase(Locale.ROOT);
        if (orderCode != null && (orderCode.isEmpty() || orderCode.length() > 30))
            throw new StoreException(400, "INVALID_REVIEW", "Mã đơn không hợp lệ");
        IOrderEligibilityPort.Eligibility eligibility = request.orderId() != null
                ? orders.check(request.orderId(), customerId)
                : orders.checkByCode(orderCode, customerId);
        if (eligibility == null || !eligibility.eligible() || !storeId.equals(eligibility.storeId())
                || !customerId.equals(eligibility.customerId()))
            throw new StoreException(403, "REVIEW_NOT_ALLOWED", "Chỉ được đánh giá đơn đã hoàn thành của chính bạn tại cửa hàng này");
        String comment = request.comment() == null ? null : request.comment().trim();
        return reviews.save(storeId, customerId, customerName.trim(),
                new ReviewView.Create(eligibility.orderId(), null, request.rating(),
                        comment == null || comment.isEmpty() ? null : comment));
    }

    public ReviewView.Page list(Long storeId, int page, int size) {
        if (page < 0 || size < 1 || size > 100)
            throw new StoreException(400, "INVALID_PAGINATION", "Trang hoặc kích thước trang không hợp lệ");
        requireApproved(storeId);
        return reviews.findByStoreId(storeId, page, size);
    }

    private void requireApproved(Long storeId) {
        if (storeId == null || storeId <= 0 || stores.findApprovedById(storeId).isEmpty())
            throw new StoreException(404, "STORE_NOT_FOUND", "Không tìm thấy cửa hàng");
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
