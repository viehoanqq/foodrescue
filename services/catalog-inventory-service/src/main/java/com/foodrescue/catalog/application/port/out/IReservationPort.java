package com.foodrescue.catalog.application.port.out;

import com.foodrescue.catalog.domain.model.ReservationRequest;
import com.foodrescue.catalog.domain.model.ReservationResult;
import java.time.Instant;
import java.util.UUID;

public interface IReservationPort {
    ReservationResult reserve(ReservationRequest request);
    ReservationResult commit(UUID reservationId);
    ReservationResult release(UUID reservationId);
    ReservationResult load(UUID reservationId);
    int expireDueReservations(Instant expiredBefore);
}
