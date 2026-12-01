package com.foodrescue.store.infrastructure.messaging.outbox;

import com.foodrescue.buildingblocks.events.MessagingNames;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Publishes committed Store outbox events at least once. Consumers deduplicate eventId. */
@Component
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 20;
    private static final int LEASE_SECONDS = 180;
    private static final int MAX_BACKOFF_SECONDS = 300;
    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final JpaOutboxRepository outbox;
    private final RabbitTemplate rabbit;
    private final TransactionTemplate transactions;

    public OutboxPublisher(JpaOutboxRepository outbox, RabbitTemplate rabbit, TransactionTemplate transactions) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.transactions = transactions;
        this.rabbit.setMandatory(true);
    }

    @Scheduled(fixedDelayString = "${outbox.poll-ms:1000}")
    public void publish() {
        List<JpaOutboxRepository.PendingEvent> batch = transactions.execute(status -> outbox.claimBatch(BATCH_SIZE, LEASE_SECONDS));
        if (batch == null || batch.isEmpty()) return;
        for (JpaOutboxRepository.PendingEvent event : batch) {
            try {
                CorrelationData correlation = new CorrelationData(event.eventId());
                rabbit.convertAndSend(MessagingNames.EVENTS_EXCHANGE, event.eventType(), event.payload(), message -> {
                    message.getMessageProperties().setMessageId(event.eventId());
                    message.getMessageProperties().setContentType(MessageProperties.CONTENT_TYPE_JSON);
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return message;
                }, correlation);
                var confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (confirm == null || !confirm.isAck() || correlation.getReturned() != null) {
                    throw new IllegalStateException("RabbitMQ returned or did not confirm event " + event.eventId());
                }
                outbox.markPublished(event);
            } catch (Exception ex) {
                if (ex instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                log.warn("Failed to publish store outbox event {} (attempt {})",
                        event.eventId(), event.attempts(), ex);
                String error = ex.getClass().getSimpleName() + ": " + String.valueOf(ex.getMessage());
                outbox.markFailed(event, retryDelay(event.attempts()),
                        error.substring(0, Math.min(error.length(), 1000)));
            }
        }
    }

    private int retryDelay(int attempts) {
        return Math.min(MAX_BACKOFF_SECONDS, 1 << Math.min(attempts, 8));
    }
}
