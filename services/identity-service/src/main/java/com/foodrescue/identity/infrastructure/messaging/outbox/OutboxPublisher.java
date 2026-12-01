package com.foodrescue.identity.infrastructure.messaging.outbox;

import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.JpaOutboxRepository;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * At-least-once publisher. Claim bằng lease ngắn trong transaction tách biệt,
 * không giữ DB transaction/lock trong lúc chờ broker confirm.
 */
@Component
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int LEASE_SECONDS = 30;
    private static final long MAX_BACKOFF_SECONDS = 300;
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
        List<JpaOutboxRepository.PendingEvent> claimed = transactions.execute(status -> outbox.claimBatch(LEASE_SECONDS));
        if (claimed == null || claimed.isEmpty()) {
            return;
        }
        for (JpaOutboxRepository.PendingEvent event : claimed) {
            try {
                CorrelationData correlation = new CorrelationData(event.id());
                rabbit.convertAndSend(MessagingNames.EVENTS_EXCHANGE, event.type(), event.payload(),
                        message -> {
                            message.getMessageProperties().setMessageId(event.id());
                            message.getMessageProperties().setContentType("application/json");
                            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            return message;
                        }, correlation);
                var confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (confirm == null || !confirm.isAck() || correlation.getReturned() != null) {
                    throw new IllegalStateException("RabbitMQ returned or did not confirm event " + event.id());
                }
                transactions.executeWithoutResult(status -> outbox.markPublished(event.id()));
            } catch (Exception ex) {
                if (ex instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                int nextAttempts = event.attempts() + 1;
                long backoffSeconds = Math.min(MAX_BACKOFF_SECONDS, 1L << Math.min(nextAttempts, 8));
                String error = sanitizeError(ex);
                log.warn("Failed to publish identity outbox event {} (attempt {})", event.id(), nextAttempts, ex);
                transactions.executeWithoutResult(status ->
                        outbox.markFailed(event.id(), nextAttempts, backoffSeconds, error));
            }
        }
    }

    private static String sanitizeError(Exception ex) {
        String message = ex.getClass().getSimpleName() + (ex.getMessage() != null ? ": " + ex.getMessage() : "");
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
