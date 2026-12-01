package com.foodrescue.identity.infrastructure.adapter.out.persistence;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class JpaOutboxRepository {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final EntityManager entityManager;

    public JpaOutboxRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<PendingEvent> claimBatch(int leaseSeconds) {
        LocalDateTime now = LocalDateTime.now(VIETNAM_ZONE);
        LocalDateTime leaseUntil = now.plusSeconds(leaseSeconds);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(
                "SELECT event_id, event_type, CAST(payload AS CHAR), attempts FROM outbox_events "
                        + "WHERE published_at IS NULL "
                        + "AND (next_attempt_at IS NULL OR next_attempt_at <= :now) "
                        + "ORDER BY occurred_at LIMIT 50 FOR UPDATE SKIP LOCKED")
                .setParameter("now", now)
                .getResultList();
        List<PendingEvent> claimed = rows.stream()
                .map(row -> new PendingEvent(
                        (String) row[0],
                        (String) row[1],
                        (String) row[2],
                        ((Number) row[3]).intValue()))
                .toList();
        if (!claimed.isEmpty()) {
            List<String> eventIds = claimed.stream().map(PendingEvent::id).toList();
            entityManager.createNativeQuery(
                    "UPDATE outbox_events SET next_attempt_at = :leaseUntil "
                            + "WHERE event_id IN (:eventIds) AND published_at IS NULL")
                    .setParameter("leaseUntil", leaseUntil)
                    .setParameter("eventIds", eventIds)
                    .executeUpdate();
        }
        return claimed;
    }

    public void markPublished(String eventId) {
        entityManager.createNativeQuery(
                "UPDATE outbox_events "
                        + "SET published_at = :publishedAt, attempts = attempts + 1, "
                        + "next_attempt_at = NULL, last_error = NULL "
                        + "WHERE event_id = :eventId AND published_at IS NULL")
                .setParameter("publishedAt", LocalDateTime.now(VIETNAM_ZONE))
                .setParameter("eventId", eventId)
                .executeUpdate();
    }

    public void markFailed(String eventId, int nextAttempts, long backoffSeconds, String error) {
        entityManager.createNativeQuery(
                "UPDATE outbox_events "
                        + "SET attempts = :attempts, next_attempt_at = :nextAttemptAt, last_error = :lastError "
                        + "WHERE event_id = :eventId AND published_at IS NULL")
                .setParameter("attempts", nextAttempts)
                .setParameter("nextAttemptAt", LocalDateTime.now(VIETNAM_ZONE).plusSeconds(backoffSeconds))
                .setParameter("lastError", error)
                .setParameter("eventId", eventId)
                .executeUpdate();
    }

    public record PendingEvent(String id, String type, String payload, int attempts) {}
}
