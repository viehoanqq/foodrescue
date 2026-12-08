package com.foodrescue.order.application.usecase;

import com.foodrescue.buildingblocks.http.InternalServiceException;
import com.foodrescue.order.application.port.out.IInventoryPort;
import com.foodrescue.order.application.port.out.IOutboxPort;
import com.foodrescue.order.domain.model.StockReservation;
import com.foodrescue.order.domain.model.enums.OrderStatus;
import com.foodrescue.order.domain.model.enums.PaymentStatus;
import com.foodrescue.order.domain.model.enums.ReservationCommitStatus;
import com.foodrescue.order.domain.model.enums.ReservationStatus;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderItemRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.SpringDataOrderRepository;
import com.foodrescue.order.infrastructure.adapter.out.persistence.entity.OrderEntity;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class ReservationCommitWorker {
    private static final Logger log = LoggerFactory.getLogger(ReservationCommitWorker.class);
    private static final List<OrderStatus> COMMITTABLE_STATUSES =
            List.of(OrderStatus.CONFIRMED, OrderStatus.COMPLETED, OrderStatus.NO_SHOW);
    private static final int BATCH_SIZE = 50;
    private static final long INITIAL_RETRY_SECONDS = 15;
    private static final long MAX_RETRY_SECONDS = 900;

    private final SpringDataOrderRepository orders;
    private final SpringDataOrderItemRepository orderItems;
    private final IInventoryPort inventory;
    private final IOutboxPort outbox;
    private final TransactionTemplate transactions;

    public ReservationCommitWorker(SpringDataOrderRepository orders, SpringDataOrderItemRepository orderItems,
            IInventoryPort inventory, IOutboxPort outbox, TransactionTemplate transactions) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.inventory = inventory;
        this.outbox = outbox;
        this.transactions = transactions;
    }

    @Scheduled(fixedDelayString = "${reservation.commit.poll-ms:15000}")
    public void commitPaidReservations() {
        List<Long> orderIds = orders.findPendingReservationCommitIds(ReservationCommitStatus.PENDING,
                PaymentStatus.PAID, COMMITTABLE_STATUSES, LocalDateTime.now(OrderOutboxSupport.VIETNAM_ZONE),
                PageRequest.of(0, BATCH_SIZE));
        for (Long orderId : orderIds) commitOne(orderId);
    }

    private void commitOne(Long orderId) {
        OrderEntity snapshot = orders.findById(orderId).orElse(null);
        if (!isPending(snapshot)) return;

        UUID reservationId = snapshot.getReservationId();
        try {
            StockReservation committed = inventory.commit(reservationId, UUID.randomUUID());
            if (committed == null || !reservationId.equals(committed.reservationId())
                    || ReservationStatus.tryParse(committed.status()).orElse(null) != ReservationStatus.COMMITTED) {
                throw new IllegalStateException("Catalog did not confirm the reservation commit");
            }
            markCommitted(orderId);
        } catch (InternalServiceException ex) {
            if (ex.status() == 409 || isReservationNotFound(ex)) {
                handleUnavailableReservation(orderId);
            } else {
                scheduleRetry(orderId);
                log.warn("Reservation commit for order {} will retry after Catalog HTTP {}",
                        orderId, ex.status(), ex);
            }
        } catch (RuntimeException ex) {
            scheduleRetry(orderId);
            log.warn("Reservation commit for order {} will retry", orderId, ex);
        }
    }

    private boolean isReservationNotFound(InternalServiceException ex) {
        return ex.status() == 404 && ex.responseBody() != null
                && ex.responseBody().contains("RESERVATION_NOT_FOUND");
    }

    private void scheduleRetry(Long orderId) {
        transactions.executeWithoutResult(status -> orders.findLockedById(orderId).ifPresent(order -> {
            if (!isPending(order)) return;
            int attempts = order.getReservationCommitAttempts() + 1;
            int exponent = Math.min(attempts - 1, 6);
            long delaySeconds = Math.min(INITIAL_RETRY_SECONDS * (1L << exponent), MAX_RETRY_SECONDS);
            order.setReservationCommitAttempts(attempts);
            order.setReservationCommitNextAttemptAt(
                    LocalDateTime.now(OrderOutboxSupport.VIETNAM_ZONE).plus(Duration.ofSeconds(delaySeconds)));
            orders.save(order);
        }));
    }

    private void markCommitted(Long orderId) {
        transactions.executeWithoutResult(status -> orders.findLockedById(orderId).ifPresent(order -> {
            if (isPending(order)) {
                order.setReservationCommitStatus(ReservationCommitStatus.COMMITTED);
                order.setReservationCommitNextAttemptAt(null);
                orders.save(order);
            }
        }));
    }

    private void handleUnavailableReservation(Long orderId) {
        transactions.executeWithoutResult(status -> orders.findLockedById(orderId).ifPresent(order -> {
            if (!isPending(order)) return;
            order.setReservationCommitStatus(ReservationCommitStatus.FAILED);
            order.setReservationCommitNextAttemptAt(null);
            if (order.getStatus() == OrderStatus.CONFIRMED) {
                LocalDateTime cancelledAt = LocalDateTime.now(OrderOutboxSupport.VIETNAM_ZONE);
                order.setStatus(OrderStatus.CANCELLED);
                order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
                order.setCancelReason("Không thể xác nhận tồn kho sau thanh toán");
                order.setCancelledAt(cancelledAt);
                order.setAggregateVersion(order.getAggregateVersion() + 1);
                OrderEntity saved = orders.save(order);
                var items = orderItems.findByOrderId(orderId);
                outbox.append(OrderOutboxSupport.stateChangedEvent(saved, items, UUID.randomUUID(), null));
                outbox.append(OrderOutboxSupport.refundRequiredEvent(
                        saved, "RESERVATION_COMMIT_FAILED", cancelledAt, UUID.randomUUID(), null));
                log.error("Paid order {} was cancelled because its inventory reservation is unavailable", orderId);
            } else {
                orders.save(order);
                log.error("Paid terminal order {} has an unavailable inventory reservation; manual review is required",
                        orderId);
            }
        }));
    }

    private boolean isPending(OrderEntity order) {
        return order != null
                && order.getReservationId() != null
                && order.getReservationCommitStatus() == ReservationCommitStatus.PENDING
                && order.getPaymentStatus() == PaymentStatus.PAID
                && COMMITTABLE_STATUSES.contains(order.getStatus());
    }
}
