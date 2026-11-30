package com.foodrescue.finance;

import com.foodrescue.finance.application.port.out.*;
import com.foodrescue.finance.application.usecase.PaymentReconciliationUseCase;
import com.foodrescue.finance.domain.model.PaymentInquiry.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class PaymentReconciliationUseCaseTest {
    final PendingPaymentStore store = mock(PendingPaymentStore.class);
    final PaymentInquiryGateway gateway = mock(PaymentInquiryGateway.class);
    final Clock clock = Clock.fixed(Instant.parse("2026-11-30T00:15:00Z"), ZoneOffset.UTC);
    final PaymentReconciliationUseCase useCase = new PaymentReconciliationUseCase(store, gateway, clock);
    final Task task = new Task(1, 15, "ref", new BigDecimal("50000"), "20261130070000",
            LocalDateTime.of(2026, 11, 30, 7, 10), UUID.randomUUID(), UUID.randomUUID(), 1, null);

    @Test
    void disabledConfigurationDoesNotConsumeAttempts() {
        assertEquals(0, useCase.reconcileBatch(20));
        verifyNoInteractions(store);
    }

    @Test
    void transportRetryDoesNotInventFailure() {
        when(gateway.available()).thenReturn(true);
        when(store.claim(null, null)).thenReturn(Optional.of(task));
        when(gateway.query(eq(task), any())).thenReturn(Result.retry("QUERY_TRANSPORT_ERROR"));
        assertEquals(1, useCase.reconcileBatch(1));
        verify(store).complete(task, Result.retry("QUERY_TRANSPORT_ERROR"));
    }

    @Test
    void noDuePaymentDoesNotContactGateway() {
        when(gateway.available()).thenReturn(true);
        when(store.claim(null, null)).thenReturn(Optional.empty());
        assertEquals(0, useCase.reconcileBatch(20));
        verify(gateway, never()).query(any(), any());
    }
}
