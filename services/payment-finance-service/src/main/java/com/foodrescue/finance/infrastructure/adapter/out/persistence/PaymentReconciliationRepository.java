package com.foodrescue.finance.infrastructure.adapter.out.persistence;

import com.foodrescue.finance.infrastructure.adapter.out.persistence.entity.PaymentReconciliationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentReconciliationRepository extends JpaRepository<PaymentReconciliationEntity, Long> {}
