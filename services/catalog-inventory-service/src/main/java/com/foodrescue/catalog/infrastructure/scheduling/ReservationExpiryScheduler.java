package com.foodrescue.catalog.infrastructure.scheduling;

import com.foodrescue.catalog.application.usecase.ReservationService;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.reservation-expiry.enabled", havingValue = "true")
public class ReservationExpiryScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryScheduler.class);
    private static final Duration MAX_EXPIRY_DELAY = Duration.ofHours(1);
    private final ReservationService reservations;
    private final Duration grace;

    public ReservationExpiryScheduler(ReservationService reservations,
            @Value("${app.reservation-expiry.grace:PT30M}") Duration grace) {
        if (grace.isNegative() || grace.compareTo(MAX_EXPIRY_DELAY) > 0) {
            throw new IllegalArgumentException("Reservation expiry grace must be between 0 and 1 hour");
        }
        this.reservations = reservations;
        this.grace = grace;
    }

    @Scheduled(fixedDelayString = "${app.reservation-expiry.poll-ms:60000}")
    public void expireDueReservations() {
        int expired = reservations.expireDueReservations(Instant.now().minus(grace));
        if (expired > 0) log.info("Expired {} stale catalog reservations", expired);
    }
}
