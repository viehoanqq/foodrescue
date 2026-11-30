package com.foodrescue.finance.application.usecase;

import com.foodrescue.finance.application.port.out.*;
import com.foodrescue.finance.domain.exception.FinanceException;
import com.foodrescue.finance.domain.model.PaymentInquiry.*;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

/** Claim and completion have short transactions; the remote call deliberately has none. */
public class PaymentReconciliationUseCase {
    private final PendingPaymentStore store;
    private final PaymentInquiryGateway gateway;
    private final Clock clock;

    public PaymentReconciliationUseCase(PendingPaymentStore store, PaymentInquiryGateway gateway, Clock clock) {
        this.store = store;
        this.gateway = gateway;
        this.clock = clock;
    }

    public int reconcileBatch(int limit) {
        if (!gateway.available()) return 0;
        int processed = 0;
        for (int i = 0; i < limit; i++) {
            var task = store.claim(null, null);
            if (task.isEmpty()) break;
            reconcile(task.get());
            processed++;
        }
        return processed;
    }

    public Map<String, Object> reconcile(long paymentId, long actorId) {
        if (!gateway.available())
            throw new FinanceException(503, "VNPAY_NOT_CONFIGURED", "Chưa cấu hình đối soát VNPay");
        store.detail(paymentId); // Return 404 for an unknown payment, rather than silently skipping it.
        var task = store.claim(paymentId, actorId);
        task.ifPresent(this::reconcile);
        var result = new java.util.LinkedHashMap<>(store.detail(paymentId));
        result.put("queried", task.isPresent());
        return result;
    }

    private void reconcile(Task task) {
        Result result;
        try {
            result = gateway.query(task, LocalDateTime.ofInstant(clock.instant(), ZoneId.of("Asia/Ho_Chi_Minh")));
        } catch (RuntimeException ex) {
            result = Result.review("QUERY_PROCESSING_ERROR");
        }
        store.complete(task, result);
    }
}
