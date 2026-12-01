package com.foodrescue.catalog.infrastructure.scheduling;

import com.foodrescue.catalog.application.usecase.BatchManagementUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class BatchExpiryScheduler {
    private static final Logger log = LoggerFactory.getLogger(BatchExpiryScheduler.class);
    private final BatchManagementUseCase batches;

    public BatchExpiryScheduler(BatchManagementUseCase batches) {
        this.batches = batches;
    }

    @Scheduled(fixedDelayString = "${catalog.batch-expiry.poll-ms:60000}")
    public void expireAvailableBatches() {
        int expired = batches.expireAvailableBatches();
        if (expired > 0) log.info("Expired {} catalog batches", expired);
    }
}
