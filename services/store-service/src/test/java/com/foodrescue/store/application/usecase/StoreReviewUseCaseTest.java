package com.foodrescue.store.application.usecase;

import com.foodrescue.store.application.port.out.IOrderEligibilityPort;
import com.foodrescue.store.application.port.out.IReviewRepository;
import com.foodrescue.store.application.port.out.IStoreRepository;
import com.foodrescue.store.domain.model.ReviewView;
import com.foodrescue.store.domain.model.StoreView;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

class StoreReviewUseCaseTest {
    private final IStoreRepository stores = mock(IStoreRepository.class);
    private final IReviewRepository reviews = mock(IReviewRepository.class);
    private final IOrderEligibilityPort orders = mock(IOrderEligibilityPort.class);
    private final StoreReviewUseCase useCase = new StoreReviewUseCase(stores, reviews, orders);

    @Test
    void storesAuthenticatedProfileNameOnEligibleReview() {
        var storeId = 7L;
        var customerId = 42L;
        var orderId = 99L;
        var request = new ReviewView.Create(orderId, 5, "  Great food  ");
        var saved = new ReviewView.Item(1L, orderId, "Nguyen An", 5, "Great food", null);
        when(stores.findApprovedById(storeId)).thenReturn(Optional.of(
                new StoreView.Detail(storeId, "Store", null, null, null, null, null, null, null, 0, null, null)));
        when(orders.check(orderId, customerId))
                .thenReturn(new IOrderEligibilityPort.Eligibility(true, orderId, storeId, customerId, "COMPLETED"));
        when(reviews.save(storeId, customerId, "Nguyen An",
                new ReviewView.Create(orderId, 5, "Great food"))).thenReturn(saved);

        assertSame(saved, useCase.create(storeId, customerId, " Nguyen An ", request));

        verify(reviews).save(storeId, customerId, "Nguyen An",
                new ReviewView.Create(orderId, 5, "Great food"));
    }

    @Test
    void acceptsDisplayedOrderCodeAndPersistsResolvedOrderId() {
        var storeId = 7L;
        var customerId = 42L;
        var orderCode = " FR-261210-6673 ";
        var orderId = 99L;
        var request = new ReviewView.Create(null, orderCode, 5, null);
        var saved = new ReviewView.Item(1L, orderId, "Nguyen An", 5, null, null);
        when(stores.findApprovedById(storeId)).thenReturn(Optional.of(
                new StoreView.Detail(storeId, "Store", null, null, null, null, null, null, null, 0, null, null)));
        when(orders.checkByCode("FR-261210-6673", customerId))
                .thenReturn(new IOrderEligibilityPort.Eligibility(true, orderId, storeId, customerId, "COMPLETED"));
        when(reviews.save(storeId, customerId, "Nguyen An",
                new ReviewView.Create(orderId, null, 5, null))).thenReturn(saved);

        assertSame(saved, useCase.create(storeId, customerId, "Nguyen An", request));

        verify(orders).checkByCode("FR-261210-6673", customerId);
        verify(reviews).save(storeId, customerId, "Nguyen An",
                new ReviewView.Create(orderId, null, 5, null));
    }
}
