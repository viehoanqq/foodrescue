package com.foodrescue.finance.domain.model;

import com.foodrescue.finance.domain.model.FinanceModels.Callback;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public final class PaymentInquiry {
    private PaymentInquiry() {}

    public record Task(long paymentId, long orderId, String txnRef, BigDecimal amount,
                       String transactionDate, LocalDateTime expiresAt, UUID token,
                       UUID requestId, int attempt, Long actorId) {}

    public enum Outcome { SUCCESS, FAILED, RETRY, REVIEW }

    public record Result(Outcome outcome, Callback callback, String code, String gatewayStatus) {
        public static Result retry(String code) {
            return new Result(Outcome.RETRY, null, code, null);
        }

        public static Result review(String code) {
            return new Result(Outcome.REVIEW, null, code, null);
        }
    }
}
