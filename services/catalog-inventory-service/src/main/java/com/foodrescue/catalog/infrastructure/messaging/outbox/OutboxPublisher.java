package com.foodrescue.catalog.infrastructure.messaging.outbox;

import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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
 * không giữ DB transaction/connection mở trong lúc chờ broker confirm.
 */
@Component
public class OutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final Duration CLAIM_LEASE = Duration.ofSeconds(30);
    private static final long MAX_BACKOFF_SECONDS = 300;
    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final RabbitTemplate rabbit;
    private final TransactionTemplate transactions;

    @PersistenceContext
    private EntityManager entityManager;

    public OutboxPublisher(RabbitTemplate rabbit, TransactionTemplate transactions) {
        this.rabbit = rabbit;
        this.transactions = transactions;
        this.rabbit.setMandatory(true);
    }

    @Scheduled(fixedDelayString = "${outbox.poll-ms:1000}")
    public void publish() {
        List<ClaimedEvent> claimed = claimBatch();
        for (ClaimedEvent event : claimed) {
            try {
                CorrelationData correlation = new CorrelationData(event.eventId().toString());
                rabbit.convertAndSend(MessagingNames.EVENTS_EXCHANGE, event.eventType(), event.payload(),
                        message -> {
                            message.getMessageProperties().setMessageId(event.eventId().toString());
                            message.getMessageProperties().setContentType("application/json");
                            message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                            return message;
                        }, correlation);
                var confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                if (confirm == null || !confirm.isAck() || correlation.getReturned() != null) {
                    throw new IllegalStateException("RabbitMQ returned or did not confirm event " + event.eventId());
                }
                markPublished(event.eventId());
            } catch (Exception ex) {
                if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
                log.warn("Failed to publish catalog outbox event {} (attempt {})",
                        event.eventId(), event.attempts() + 1, ex);
                scheduleRetry(event.eventId(), event.attempts() + 1, sanitizeError(ex));
            }
        }
    }

    private List<ClaimedEvent> claimBatch() {
        return transactions.execute(status -> {
            Instant now = Instant.now();
            Instant leaseUntil = now.plus(CLAIM_LEASE);
            @SuppressWarnings("unchecked")
            List<OutboxEventEntity> rows = entityManager.createNativeQuery(
                    "SELECT * FROM outbox_events " +
                    "WHERE published_at IS NULL AND (next_attempt_at IS NULL OR next_attempt_at <= :now) " +
                    "ORDER BY occurred_at LIMIT 50 FOR UPDATE SKIP LOCKED", OutboxEventEntity.class)
                    .setParameter("now", Timestamp.from(now))
                    .getResultList();
            for (OutboxEventEntity row : rows) {
                row.claimLease(leaseUntil);
            }
            return rows.stream()
                    .map(row -> new ClaimedEvent(row.getEventId(), row.getEventType(),
                            row.getPayload().toString(), row.getAttempts()))
                    .toList();
        });
    }

    private void markPublished(UUID eventId) {
        transactions.executeWithoutResult(status -> entityManager.createNativeQuery(
                "UPDATE outbox_events " +
                "SET published_at = :publishedAt, attempts = attempts + 1, next_attempt_at = NULL, last_error = NULL " +
                "WHERE event_id = :eventId AND published_at IS NULL")
                .setParameter("publishedAt", Timestamp.from(Instant.now()))
                .setParameter("eventId", eventId)
                .executeUpdate());
    }

    private void scheduleRetry(UUID eventId, int nextAttempts, String error) {
        long backoffSeconds = Math.min(MAX_BACKOFF_SECONDS, 1L << Math.min(nextAttempts, 8));
        Instant nextAttemptAt = Instant.now().plusSeconds(backoffSeconds);
        transactions.executeWithoutResult(status -> entityManager.createNativeQuery(
                "UPDATE outbox_events " +
                "SET attempts = :attempts, next_attempt_at = :nextAttemptAt, last_error = :lastError " +
                "WHERE event_id = :eventId AND published_at IS NULL")
                .setParameter("attempts", nextAttempts)
                .setParameter("nextAttemptAt", Timestamp.from(nextAttemptAt))
                .setParameter("lastError", error)
                .setParameter("eventId", eventId)
                .executeUpdate());
    }

    private static String sanitizeError(Exception ex) {
        String message = ex.getClass().getSimpleName() + (ex.getMessage() != null ? ": " + ex.getMessage() : "");
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private record ClaimedEvent(UUID eventId, String eventType, String payload, int attempts) {}
}
