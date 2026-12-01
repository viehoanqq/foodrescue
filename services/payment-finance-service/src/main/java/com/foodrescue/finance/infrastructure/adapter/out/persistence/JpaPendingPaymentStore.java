package com.foodrescue.finance.infrastructure.adapter.out.persistence;

import com.foodrescue.finance.application.port.out.PendingPaymentStore;
import com.foodrescue.finance.domain.exception.FinanceException;
import com.foodrescue.finance.domain.model.PaymentInquiry.*;
import com.foodrescue.finance.infrastructure.adapter.out.persistence.entity.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

@Repository
public class JpaPendingPaymentStore implements PendingPaymentStore {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final JpaFinanceQueries db;
    private final JpaFinanceLedger ledger;
    private final PaymentRepository payments;
    private final PaymentReconciliationRepository reconciliations;
    private final PaymentInquiryAttemptRepository attempts;
    private final Clock clock;
    private final int graceSeconds, maxAttempts;

    public JpaPendingPaymentStore(JpaFinanceQueries db, JpaFinanceLedger ledger, PaymentRepository payments,
            PaymentReconciliationRepository reconciliations, PaymentInquiryAttemptRepository attempts, Clock clock,
            @Value("${finance.payment-reconciliation.grace-seconds:120}") int graceSeconds,
            @Value("${finance.payment-reconciliation.max-attempts:12}") int maxAttempts) {
        this.db = db;
        this.ledger = ledger;
        this.payments = payments;
        this.reconciliations = reconciliations;
        this.attempts = attempts;
        this.clock = clock;
        if (graceSeconds < 0 || maxAttempts < 1) throw new IllegalArgumentException("Invalid reconciliation settings");
        this.graceSeconds = graceSeconds;
        this.maxAttempts = maxAttempts;
    }

    @Override
    @Transactional
    public Optional<Task> claim(Long paymentId, Long actorId) {
        Instant now = clock.instant();
        var args = new ArrayList<Object>();
        args.add(LocalDateTime.ofInstant(now, ZONE).minusSeconds(graceSeconds));
        args.add(now);
        args.add(now);
        String filter = paymentId == null ? " AND coalesce(r.state,'WAITING')<>'MANUAL_REVIEW'" : " AND p.id=?";
        if (paymentId != null) args.add(paymentId);
        // Lock one payment only; never hold a database transaction while waiting on VNPay.
        var ids = db.queryForList("""
SELECT p.id FROM payments p LEFT JOIN payment_reconciliations r ON r.payment_id=p.id
WHERE p.status='PENDING' AND coalesce(p.expires_at,p.created_at+interval '15 minutes')<=?
AND (r.claim_until IS NULL OR r.claim_until<=?) AND (r.next_attempt_at IS NULL OR r.next_attempt_at<=?)
""" + filter + " ORDER BY coalesce(r.next_attempt_at,coalesce(p.expires_at,p.created_at+interval '15 minutes')"
                        + " AT TIME ZONE 'Asia/Ho_Chi_Minh'),p.id LIMIT 1 FOR UPDATE OF p SKIP LOCKED",
                Long.class, args.toArray());
        if (ids.isEmpty()) return Optional.empty();
        var payment = payments.findById(ids.get(0)).orElseThrow();
        var state = reconciliations.findById(payment.getId()).orElseGet(PaymentReconciliationEntity::new);
        if (state.getPaymentId() != null) db.refresh(state);
        state.setPaymentId(payment.getId());
        // A previous worker died after claiming: retain its attempt in the audit trail.
        if (state.getClaimToken() != null) {
            db.update("UPDATE payment_inquiry_attempts SET outcome='ABANDONED',completed_at=? "
                    + "WHERE payment_id=? AND completed_at IS NULL", now, payment.getId());
        }
        UUID token = UUID.randomUUID(), requestId = UUID.randomUUID();
        state.setState("IN_PROGRESS");
        state.setAttempts(state.getAttempts() + 1);
        state.setClaimToken(token);
        state.setClaimUntil(now.plusSeconds(60));
        reconciliations.saveAndFlush(state);
        var attempt = new PaymentInquiryAttemptEntity();
        attempt.setRequestId(requestId);
        attempt.setPaymentId(payment.getId());
        attempt.setActorId(actorId);
        attempt.setRequestedAt(now);
        attempt.setOutcome("IN_PROGRESS");
        attempts.saveAndFlush(attempt);
        return Optional.of(new Task(payment.getId(), payment.getOrderId(), payment.getTxnRef(), payment.getAmount(),
                payment.getGatewayCreateDate(), payment.getExpiresAt(), token, requestId,
                state.getAttempts(), actorId));
    }

    @Override
    @Transactional
    public void complete(Task task, Result result) {
        ledger.lock("order:" + task.orderId());
        var payment = payments.findById(task.paymentId()).orElseThrow();
        var state = reconciliations.findById(task.paymentId()).orElseThrow();
        // HTTP requests may reuse an OSIV persistence context across claim and completion.
        // Reload after the order lock so a concurrent IPN cannot be overwritten by cached entities.
        db.refresh(payment);
        db.refresh(state);
        Instant now = clock.instant();
        boolean owned = task.token().equals(state.getClaimToken()) && state.getClaimUntil().isAfter(now);
        var attempt = attempts.findById(task.requestId()).orElseThrow();
        if (!owned || !"PENDING".equals(payment.getStatus())) {
            if (attempt.getCompletedAt() == null) {
                attempt.setCompletedAt(now);
                attempt.setOutcome("SUPERSEDED");
                attempts.save(attempt);
            }
            return;
        }
        if (result.outcome() == Outcome.SUCCESS || result.outcome() == Outcome.FAILED) {
            var callback = result.callback();
            if (callback == null || callback.amount() == null || !task.txnRef().equals(callback.txnRef())
                    || task.amount().compareTo(callback.amount()) != 0
                    || (result.outcome() == Outcome.SUCCESS) != callback.success()
                    || (result.outcome() == Outcome.FAILED && !"02".equals(callback.transactionStatus()))) {
                result = Result.review("QUERY_RESULT_MISMATCH");
            } else {
                var reply = ledger.ipn(callback, task.requestId());
                if (!"00".equals(reply.get("RspCode"))) result = Result.review("PAYMENT_UPDATE_CONFLICT");
                db.refresh(state); // IPN also resolves the reconciliation row atomically.
            }
        }
        boolean resolved = result.outcome() == Outcome.SUCCESS || result.outcome() == Outcome.FAILED;
        boolean review = result.outcome() == Outcome.REVIEW || (!resolved && task.attempt() >= maxAttempts);
        state.setState(resolved ? "RESOLVED" : review ? "MANUAL_REVIEW" : "RETRY");
        state.setLastCheckedAt(now);
        state.setLastCode(result.code());
        state.setClaimToken(null);
        state.setClaimUntil(null);
        long delay = Math.min(1800, 60L * (1L << Math.min(task.attempt() - 1, 5)));
        state.setNextAttemptAt(resolved ? null : now.plusSeconds(review ? 60 : delay));
        reconciliations.save(state);
        attempt.setCompletedAt(now);
        attempt.setOutcome(review ? "MANUAL_REVIEW" : result.outcome().name());
        attempt.setResultCode(result.code());
        attempt.setGatewayStatus(result.gatewayStatus());
        attempts.save(attempt);
        ledger.event("audit.action.v1", "Payment", task.paymentId(),
                payment.getAggregateVersion(),
                Map.of("action", review ? "PAYMENT_REVIEW_REQUIRED" : "PAYMENT_RECONCILED",
                        "entityType", "Payment", "entityId", task.paymentId(), "amount", task.amount(),
                        "requestId", task.requestId(), "outcome", state.getState(), "code", result.code()),
                task.actorId(), task.requestId(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> detail(long paymentId) {
        var payment = payments.findById(paymentId).orElseThrow(() ->
                new FinanceException(404, "NOT_FOUND", "Không tìm thấy giao dịch"));
        var state = reconciliations.findById(paymentId).orElse(null);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("paymentId", paymentId);
        view.put("orderId", payment.getOrderId());
        view.put("paymentStatus", payment.getStatus());
        view.put("reconciliationState", state == null ?
                ("PENDING".equals(payment.getStatus()) ? "WAITING" : "RESOLVED") : state.getState());
        view.put("attempts", state == null ? 0 : state.getAttempts());
        view.put("lastCheckedAt", state == null ? null : state.getLastCheckedAt());
        view.put("nextAttemptAt", state == null ? null : state.getNextAttemptAt());
        view.put("lastCode", state == null ? null : state.getLastCode());
        view.put("history", attempts.findByPaymentIdOrderByRequestedAtDesc(paymentId, PageRequest.of(0, 20)));
        return view;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> manualReviews(int page, int size) {
        if (page < 0 || size < 1 || size > 100)
            throw new FinanceException(400, "VALIDATION_ERROR", "Phân trang không hợp lệ");
        return Map.of("items", db.queryForList("""
SELECT p.id AS payment_id,p.order_id,p.status,p.amount,r.attempts,r.last_checked_at,r.last_code
FROM payments p JOIN payment_reconciliations r ON r.payment_id=p.id
WHERE r.state='MANUAL_REVIEW' ORDER BY r.last_checked_at NULLS FIRST,p.id LIMIT ? OFFSET ?
""", size, (long) page * size).stream().map(JpaFinanceLedger::camel).toList(),
                "total", db.queryForObject(
                        "SELECT count(*) FROM payment_reconciliations WHERE state='MANUAL_REVIEW'", Long.class),
                "page", page, "size", size);
    }
}
