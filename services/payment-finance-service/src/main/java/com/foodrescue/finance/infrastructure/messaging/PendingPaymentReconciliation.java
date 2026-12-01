package com.foodrescue.finance.infrastructure.messaging;

import com.foodrescue.finance.application.usecase.PaymentReconciliationUseCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "finance.payment-reconciliation.enabled", havingValue = "true", matchIfMissing = true)
public class PendingPaymentReconciliation {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PendingPaymentReconciliation.class);
    private final PaymentReconciliationUseCase useCase;
    private final int batchSize;

    public PendingPaymentReconciliation(PaymentReconciliationUseCase useCase,
            @Value("${finance.payment-reconciliation.batch-size:20}") int batchSize) {
        this.useCase = useCase;
        if (batchSize < 1 || batchSize > 100) throw new IllegalArgumentException("Invalid batch size");
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${finance.payment-reconciliation.poll-ms:30000}")
    public void reconcile() {
        try {
            useCase.reconcileBatch(batchSize);
        } catch (RuntimeException ex) {
            // Failed workers leave a lease that can be reclaimed. Never log credentials or gateway payloads.
            LOG.error("Pending payment reconciliation interrupted ({})", ex.getClass().getSimpleName());
        }
    }
}
