package com.foodrescue.finance.application.port.out;

import com.foodrescue.finance.domain.model.PaymentInquiry.*;

import java.util.Map;
import java.util.Optional;

public interface PendingPaymentStore {
    Optional<Task> claim(Long paymentId, Long actorId);

    void complete(Task task, Result result);

    Map<String, Object> detail(long paymentId);

    Map<String, Object> manualReviews(int page, int size);
}
