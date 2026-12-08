package com.foodrescue.order.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.buildingblocks.http.InternalServiceException;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.domain.model.StockReservation;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.domain.model.enums.ReservationCommitStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class ReservationCommitWorkerTest {
    private final SpringDataOrderRepository orders = mock(SpringDataOrderRepository.class);
    private final SpringDataOrderItemRepository items = mock(SpringDataOrderItemRepository.class);
    private final IInventoryPort inventory = mock(IInventoryPort.class);
    private final IOutboxPort outbox = mock(IOutboxPort.class);
    private final PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
    private final ReservationCommitWorker worker = new ReservationCommitWorker(
            orders, items, inventory, outbox, new TransactionTemplate(transactionManager));

    @BeforeEach
    void setUp() {
        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    }

    private OrderEntity paidOrder() {
        OrderEntity order = new OrderEntity();
        order.setId(42L);
        order.setReservationId(UUID.randomUUID());
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setReservationCommitStatus(ReservationCommitStatus.PENDING);
        order.setAggregateVersion(2L);
        order.setTotalAmount(BigDecimal.valueOf(100_000));
        order.setCommissionAmount(BigDecimal.valueOf(10_000));
        order.setStoreEarning(BigDecimal.valueOf(90_000));
        order.setOrderCode("FR-42");
        order.setCustomerId(7L);
        order.setStoreId(9L);
        return order;
    }

    private void queueOrder(OrderEntity order) {
        when(orders.findPendingReservationCommitIds(
                eq(ReservationCommitStatus.PENDING), eq(PaymentStatus.PAID), anyList(), any(), any()))
                .thenReturn(List.of(order.getId()));
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        when(orders.findLockedById(order.getId())).thenReturn(Optional.of(order));
        when(orders.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void commitsReservationOutsideTransactionAndMarksItCommitted() {
        OrderEntity order = paidOrder();
        queueOrder(order);
        when(inventory.commit(eq(order.getReservationId()), any()))
                .thenReturn(new StockReservation(order.getReservationId(), "COMMITTED", List.of(), null, null));

        worker.commitPaidReservations();

        assertEquals(ReservationCommitStatus.COMMITTED, order.getReservationCommitStatus());
        verify(orders).save(order);
        verify(transactionManager).getTransaction(any());
    }

    @Test
    void temporaryCatalogFailureLeavesCommitPendingForRetry() {
        OrderEntity order = paidOrder();
        queueOrder(order);
        when(inventory.commit(eq(order.getReservationId()), any()))
                .thenThrow(new IllegalStateException("Catalog offline"));

        worker.commitPaidReservations();

        assertEquals(ReservationCommitStatus.PENDING, order.getReservationCommitStatus());
        assertEquals(1, order.getReservationCommitAttempts());
        var now = java.time.LocalDateTime.now(OrderOutboxSupport.VIETNAM_ZONE);
        assertTrue(order.getReservationCommitNextAttemptAt().isAfter(now));
        assertTrue(!order.getReservationCommitNextAttemptAt().isAfter(now.plusSeconds(15)));
        verify(orders).save(order);
        verify(outbox, never()).append(any());
    }

    @Test
    void unavailableReservationCancelsPaidOrderAndEmitsRefundRequest() {
        OrderEntity order = paidOrder();
        queueOrder(order);
        when(inventory.commit(eq(order.getReservationId()), any()))
                .thenThrow(new InternalServiceException(404,
                        "{\"code\":\"RESERVATION_NOT_FOUND\"}", null));
        when(items.findByOrderId(order.getId())).thenReturn(List.of());

        worker.commitPaidReservations();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, order.getPaymentStatus());
        assertEquals(ReservationCommitStatus.FAILED, order.getReservationCommitStatus());
        verify(outbox, org.mockito.Mockito.times(2)).append(any());
        verify(items).findByOrderId(order.getId());
    }

    @Test
    void unexpectedNotFoundRetriesInsteadOfCancellingPaidOrder() {
        OrderEntity order = paidOrder();
        queueOrder(order);
        when(inventory.commit(eq(order.getReservationId()), any()))
                .thenThrow(new InternalServiceException(404, "{\"error\":\"Not Found\"}", null));

        worker.commitPaidReservations();

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPaymentStatus());
        assertEquals(ReservationCommitStatus.PENDING, order.getReservationCommitStatus());
        assertEquals(1, order.getReservationCommitAttempts());
        verify(outbox, never()).append(any());
    }

    @Test
    void reservationConflictCancelsPaidOrder() {
        OrderEntity order = paidOrder();
        queueOrder(order);
        when(inventory.commit(eq(order.getReservationId()), any()))
                .thenThrow(new InternalServiceException(409, "{\"code\":\"RESERVATION_CONFLICT\"}", null));
        when(items.findByOrderId(order.getId())).thenReturn(List.of());

        worker.commitPaidReservations();

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(PaymentStatus.REFUND_PENDING, order.getPaymentStatus());
    }
}
