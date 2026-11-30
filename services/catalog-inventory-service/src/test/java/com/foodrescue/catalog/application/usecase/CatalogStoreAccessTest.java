package com.foodrescue.catalog.application.usecase;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.foodrescue.catalog.application.port.out.IStoreOwnerLookupPort;
import com.foodrescue.catalog.application.port.out.IStoreProjectionRepository;
import com.foodrescue.catalog.application.port.out.IStoreStatusPort;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.Actor;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreStatusChange;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogStoreAccessTest {
    private final IStoreProjectionRepository projections = mock(IStoreProjectionRepository.class);
    private final IStoreOwnerLookupPort owners = mock(IStoreOwnerLookupPort.class);
    private final IStoreStatusPort statuses = mock(IStoreStatusPort.class);
    private final CatalogStoreAccess access = new CatalogStoreAccess(projections, owners, statuses);

    private Actor actor(long userId, String role, Long storeId) {
        Actor actor = mock(Actor.class);
        when(actor.userId()).thenReturn(userId);
        when(actor.role()).thenReturn(role);
        when(actor.storeId()).thenReturn(storeId);
        return actor;
    }

    @Test
    void ownerFallbackLookupsByOwnerAndBackfillsProjection() {
        Actor owner = actor(7L, "STORE_OWNER", null);
        when(projections.findByOwnerId(7L)).thenReturn(Optional.empty());
        when(owners.findByOwnerId(7L)).thenReturn(Optional.of(new CatalogStore(15L, 7L, "APPROVED", 2L)));
        when(statuses.findByStoreId(15L)).thenReturn(Optional.of(new CatalogStore(15L, null, "APPROVED", 2L)));

        assertEquals(15L, access.requireManagedStoreId(owner));
        verify(projections).applyIfNewer(new StoreStatusChange(15L, 7L, StoreProjectionStatus.APPROVED, 2L));
    }

    @Test
    void ownerUsesProjectionWithoutHttpOwnerLookupWhenAvailable() {
        Actor owner = actor(7L, "STORE_OWNER", null);
        when(projections.findByOwnerId(7L)).thenReturn(Optional.of(new CatalogStore(15L, 7L, "APPROVED", 2L)));
        when(statuses.findByStoreId(15L)).thenReturn(Optional.of(new CatalogStore(15L, null, "APPROVED", 2L)));

        assertEquals(15L, access.requireManagedStoreId(owner));
        verifyNoInteractions(owners);
        verify(projections, never()).applyIfNewer(any());
    }

    @Test
    void writeCheckStillEnforcesLiveCheckoutPolicyAndSyncsNewerVersion() {
        Actor owner = actor(7L, "STORE_OWNER", null);
        CatalogStore staleApproved = new CatalogStore(15L, 7L, "APPROVED", 1L);
        when(projections.findByOwnerId(7L)).thenReturn(Optional.of(staleApproved));
        when(projections.findByStoreId(15L)).thenReturn(Optional.of(staleApproved));
        when(statuses.findByStoreId(15L)).thenReturn(Optional.of(new CatalogStore(15L, null, "LOCKED", 2L)));

        CatalogException ex = assertThrows(CatalogException.class, () -> access.requireManagedStoreId(owner));
        assertEquals("STORE_NOT_APPROVED", ex.code());
        verify(projections).applyIfNewer(new StoreStatusChange(15L, 7L, StoreProjectionStatus.LOCKED, 2L));
    }

    @Test
    void publicApprovedStoreCheckPrefersProjectionAndFallsBackToHttp() {
        when(projections.findByStoreId(15L)).thenReturn(Optional.of(new CatalogStore(15L, 7L, "APPROVED", 2L)));
        assertEquals(15L, access.requireApprovedStoreId(15L));
        verifyNoInteractions(statuses);

        when(projections.findByStoreId(16L)).thenReturn(Optional.of(new CatalogStore(16L, 8L, "LOCKED", 2L)));
        CatalogException lockedEx = assertThrows(CatalogException.class, () -> access.requireApprovedStoreId(16L));
        assertEquals("STORE_NOT_FOUND", lockedEx.code());
        verifyNoInteractions(statuses);

        when(projections.findByStoreId(20L)).thenReturn(Optional.empty());
        when(statuses.findByStoreId(20L)).thenReturn(Optional.of(new CatalogStore(20L, null, "APPROVED", 1L)));
        assertEquals(20L, access.requireApprovedStoreId(20L));
    }

    @Test
    void existingStoreCheckPrefersProjectionAndFallsBackToHttp() {
        when(projections.findByStoreId(15L)).thenReturn(Optional.of(new CatalogStore(15L, 7L, "LOCKED", 2L)));
        assertDoesNotThrow(() -> access.requireExistingStore(15L));
        verifyNoInteractions(statuses);

        when(projections.findByStoreId(21L)).thenReturn(Optional.empty());
        when(statuses.findByStoreId(21L)).thenReturn(Optional.of(new CatalogStore(21L, null, "PENDING", 1L)));
        assertDoesNotThrow(() -> access.requireExistingStore(21L));
    }

    @Test
    void staffUsesAssignedStoreIdWithoutOwnerLookup() {
        Actor staff = actor(9L, "STORE_STAFF", 15L);
        when(statuses.findByStoreId(15L)).thenReturn(Optional.of(new CatalogStore(15L, null, "APPROVED", 1L)));

        assertEquals(15L, access.requireManagedStoreId(staff));
        verifyNoInteractions(owners);

        Actor unassigned = actor(9L, "STORE_STAFF", null);
        CatalogException ex = assertThrows(CatalogException.class, () -> access.requireManagedStoreId(unassigned));
        assertEquals("STORE_NOT_ASSIGNED", ex.code());
    }
}
