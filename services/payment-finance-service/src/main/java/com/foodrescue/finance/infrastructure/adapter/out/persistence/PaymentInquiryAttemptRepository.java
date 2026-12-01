package com.foodrescue.finance.infrastructure.adapter.out.persistence;

import com.foodrescue.finance.infrastructure.adapter.out.persistence.entity.PaymentInquiryAttemptEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PaymentInquiryAttemptRepository extends JpaRepository<PaymentInquiryAttemptEntity, UUID> {
    List<PaymentInquiryAttemptEntity> findByPaymentIdOrderByRequestedAtDesc(long paymentId, Pageable page);
}
