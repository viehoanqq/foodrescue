package com.foodrescue.store.application.usecase;

import com.foodrescue.store.application.port.out.IStoreRepository;
import com.foodrescue.store.application.port.out.IStaffIdentityPort;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.CreatedStaff;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.NewStaff;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.StaffPage;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.StaffStatus;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.StaffSummary;
import com.foodrescue.store.application.port.out.IStaffIdentityPort.UpdateStaff;
import com.foodrescue.store.domain.exception.StoreException;
import com.foodrescue.store.domain.model.OwnedStore;
import com.foodrescue.store.domain.model.enums.StoreStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreStaffUseCaseTest {
    private final IStoreRepository stores = mock(IStoreRepository.class);
    private final IStaffIdentityPort identity = mock(IStaffIdentityPort.class);
    private final StoreStaffUseCase useCase = new StoreStaffUseCase(stores, identity);
    private final NewStaff staff = new NewStaff("staff@example.com", "Nhân viên", "0123456789");

    @Test
    void usesStoreOwnedByAuthenticatedUser() {
        when(stores.findByOwnerId(7L)).thenReturn(Optional.of(new OwnedStore(15L, 7L, StoreStatus.APPROVED)));
        CreatedStaff created = new CreatedStaff(30L, staff.email(), staff.fullName(), staff.phone(),
                "STORE_STAFF", 15L, "ACTIVE", true, "temporary-password");
        when(identity.create(7L, 15L, staff)).thenReturn(created);

        assertEquals(created, useCase.execute(7L, staff));
        verify(identity).create(7L, 15L, staff);
    }

    @Test
    void pendingStoreCannotCreateStaff() {
        when(stores.findByOwnerId(7L)).thenReturn(Optional.of(new OwnedStore(15L, 7L, StoreStatus.PENDING)));

        StoreException error = assertThrows(StoreException.class, () -> useCase.execute(7L, staff));

        assertEquals("STORE_NOT_APPROVED", error.code());
        verifyNoInteractions(identity);
    }

    @Test
    void mismatchedOwnerCannotCreateStaff() {
        when(stores.findByOwnerId(7L)).thenReturn(Optional.of(new OwnedStore(15L, 8L, StoreStatus.APPROVED)));

        StoreException error = assertThrows(StoreException.class, () -> useCase.execute(7L, staff));

        assertEquals("STORE_OWNER_MISMATCH", error.code());
        verifyNoInteractions(identity);
    }

    @Test
    void listNormalizesStatusAndKeywordAndRejectsInvalidStatus() {
        when(stores.findByOwnerId(7L)).thenReturn(Optional.of(new OwnedStore(15L, 7L, StoreStatus.APPROVED)));
        StaffPage page = new StaffPage(java.util.List.of(), 0, 10, 0, 0);
        when(identity.list(7L, 15L, "ACTIVE", "0987", 0, 10)).thenReturn(page);

        assertEquals(page, useCase.list(7L, " active ", " 0987 ", 0, 10));
        verify(identity).list(7L, 15L, "ACTIVE", "0987", 0, 10);

        StoreException bad = assertThrows(StoreException.class, () -> useCase.list(7L, "INVALID", null, 0, 10));
        assertEquals("VALIDATION_ERROR", bad.code());
    }

    @Test
    void updatesAndSoftDeletesStaffForApprovedStore() {
        when(stores.findByOwnerId(7L)).thenReturn(Optional.of(new OwnedStore(15L, 7L, StoreStatus.APPROVED)));
        UpdateStaff patch = new UpdateStaff("updated@example.com", "Nhân viên mới", "0912345678");
        StaffSummary summary = new StaffSummary(30L, patch.email(), patch.fullName(), patch.phone(), "ACTIVE");
        StaffStatus deleted = new StaffStatus(30L, 15L, "LOCKED", 2L);
        when(identity.update(7L, 15L, 30L, patch)).thenReturn(summary);
        when(identity.delete(7L, 15L, 30L)).thenReturn(deleted);

        assertEquals(summary, useCase.update(7L, 30L, patch));
        assertEquals(deleted, useCase.delete(7L, 30L));

        StoreException badId = assertThrows(StoreException.class, () -> useCase.delete(7L, 0L));
        assertEquals("INVALID_STAFF_ID", badId.code());
    }
}
