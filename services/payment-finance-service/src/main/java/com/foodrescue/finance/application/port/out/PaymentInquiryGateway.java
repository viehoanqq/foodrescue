package com.foodrescue.finance.application.port.out;

import com.foodrescue.finance.domain.model.PaymentInquiry.*;

import java.time.LocalDateTime;

public interface PaymentInquiryGateway {
    boolean available();

    Result query(Task task, LocalDateTime now);
}
