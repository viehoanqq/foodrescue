package com.foodrescue.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.foodrescue.catalog.application.port.out.IReservationPort;
import com.foodrescue.catalog.application.port.out.IStoreStatusPort;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.ReservationResult;
import com.foodrescue.catalog.domain.model.enums.ReservationStatus;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReservationServiceTest {
    private final IReservationPort reservations = mock(IReservationPort.class);
    private final IStoreStatusPort stores = mock(IStoreStatusPort.class);
    private final ReservationService service = new ReservationService(reservations, stores);

    @Test
    void commitDelegatesToPortWithoutCheckingStoreStatus() {
        UUID id = UUID.randomUUID();
        ReservationResult committed = new ReservationResult(id, "COMMITTED", List.of(), null, null);
        when(reservations.commit(id)).thenReturn(committed);

        assertEquals("COMMITTED", service.commit(id).status());
        verify(reservations).commit(id);
        verifyNoInteractions(stores);
    }

    @Test
    void commitConflictFromPortIsPropagated() {
        UUID id = UUID.randomUUID();
        when(reservations.commit(id)).thenThrow(
                CatalogException.conflict("RESERVATION_CONFLICT", "Reservation cannot be committed"));

        CatalogException error = assertThrows(CatalogException.class, () -> service.commit(id));

        assertEquals("RESERVATION_CONFLICT", error.code());
    }

    @Test
    void onlyHeldCanCommitAndHeldOrCommittedCanRelease() {
        assertEquals(true, ReservationStatus.HELD.canCommit());
        assertEquals(false, ReservationStatus.COMMITTED.canCommit());
        assertEquals(false, ReservationStatus.RELEASED.canCommit());
        assertEquals(true, ReservationStatus.COMMITTED.canRelease());
        assertEquals(false, ReservationStatus.RELEASED.canRelease());
    }
}
