package com.foodrescue.order.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class InternalOrderUseCaseTest {
    private final SpringDataOrderRepository orders = mock(SpringDataOrderRepository.class);
    private final InternalOrderUseCase useCase = new InternalOrderUseCase(orders);

    @Test
    void resolvesReviewEligibilityByDisplayedOrderCode() {
        OrderEntity order = new OrderEntity();
        order.setId(99L);
        order.setOrderCode("FR-261210-6673");
        order.setCustomerId(42L);
        order.setStoreId(7L);
        order.setStatus(OrderStatus.COMPLETED);
        order.setPaymentStatus(PaymentStatus.PAID);
        when(orders.findByOrderCode("FR-261210-6673")).thenReturn(Optional.of(order));

        var result = useCase.getReviewEligibilityByCode("FR-261210-6673", 42L);

        assertTrue(result.eligible());
        assertEquals(99L, result.orderId());
        assertEquals(7L, result.storeId());
        verify(orders).findByOrderCode("FR-261210-6673");
    }
}
