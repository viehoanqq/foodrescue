package com.foodrescue.store.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ReviewView {
    private ReviewView() {}

    public record Create(Long orderId, String orderCode, Integer rating, String comment) {
        public Create(Long orderId, Integer rating, String comment) {
            this(orderId, null, rating, comment);
        }
    }
    public record Item(Long id, Long orderId, String customerName, int rating, String comment,
                       LocalDateTime createdAt) {}
    public record Page(List<Item> content, BigDecimal averageRating, int page,
                       int size, long totalElements, long totalPages) {}
}
