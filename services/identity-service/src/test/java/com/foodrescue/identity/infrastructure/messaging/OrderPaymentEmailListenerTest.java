package com.foodrescue.identity.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.application.port.out.IEmailSenderPort;
import com.foodrescue.identity.domain.exception.IdentityException;
import com.foodrescue.identity.domain.model.UserAccount;
import com.foodrescue.identity.domain.model.enums.UserRole;
import com.foodrescue.identity.domain.model.enums.UserStatus;
import com.foodrescue.identity.domain.repository.IUserRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataInboxRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.entity.InboxEventEntity;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderPaymentEmailListenerTest {
    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private final ISpringDataInboxRepository inbox = mock(ISpringDataInboxRepository.class);
    private final IUserRepository users = mock(IUserRepository.class);
    private final IEmailSenderPort emailSender = mock(IEmailSenderPort.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);

    private OrderPaymentEmailListener listener;

    @BeforeEach
    void setUp() {
        doAnswer(inv -> {
            Consumer<TransactionStatus> action = inv.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactions).executeWithoutResult(any());
        when(inbox.existsById(any(InboxEventEntity.Key.class))).thenReturn(false);
        when(users.findById(8L)).thenReturn(Optional.of(customerAccount()));
        listener = new OrderPaymentEmailListener(
                json, inbox, users, emailSender, transactions, "https://sgu-foodrescue.vercel.app");
    }

    @Test
    void sendsPaymentConfirmationToCustomerAndRecordsInbox() throws Exception {
        UUID eventId = UUID.randomUUID();

        listener.receive(event(eventId));

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> plain = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailSender).ensureConfigured();
        verify(emailSender).sendHtml(eq("customer@example.com"), subject.capture(), plain.capture(), html.capture());
        assertTrue(subject.getValue().contains("FR-261206-0010"));
        assertTrue(plain.getValue().contains("50.000 đ"));
        assertTrue(plain.getValue().contains("MÃ NHẬN HÀNG: A1B2C3"));
        assertTrue(html.getValue().contains("Đơn hàng đã được thanh toán"));
        assertTrue(html.getValue().contains("A1B2C3"));
        assertTrue(html.getValue().contains("đưa"));
        assertTrue(html.getValue().contains("06/12/2026 15:05"));
        verify(inbox).insertIfAbsent(
                eq(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE), eq(eventId.toString()), any());
    }

    @Test
    void duplicateEventDoesNotSendEmailAgain() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(inbox.existsById(new InboxEventEntity.Key(
                MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE, eventId.toString()))).thenReturn(true);

        listener.receive(event(eventId));

        verifyNoInteractions(users, emailSender, transactions);
        verify(inbox, never()).insertIfAbsent(anyString(), anyString(), any());
    }

    @Test
    void unconfiguredSmtpSkipsEmailAndRecordsInbox() throws Exception {
        UUID eventId = UUID.randomUUID();
        doThrow(new IdentityException(503, "EMAIL_NOT_CONFIGURED", "Chưa cấu hình dịch vụ email"))
                .when(emailSender).ensureConfigured();

        listener.receive(event(eventId));

        verify(emailSender, never()).sendHtml(anyString(), anyString(), anyString(), anyString());
        verify(inbox).insertIfAbsent(
                eq(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE), eq(eventId.toString()), any());
    }

    @Test
    void transientSmtpFailurePropagatesWithoutMarkingInbox() throws Exception {
        UUID eventId = UUID.randomUUID();
        doThrow(new IdentityException(503, "EMAIL_SEND_FAILED", "SMTP down"))
                .when(emailSender).sendHtml(anyString(), anyString(), anyString(), anyString());

        IdentityException error = assertThrows(IdentityException.class, () -> listener.receive(event(eventId)));

        assertEquals("EMAIL_SEND_FAILED", error.code());
        verify(inbox, never()).insertIfAbsent(anyString(), anyString(), any());
    }

    @Test
    void invalidEventIsRejectedWithoutSideEffects() {
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener.receive("{\"eventId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"other.v1\"}"));
        verifyNoInteractions(users, emailSender, transactions);
    }

    private UserAccount customerAccount() {
        return new UserAccount(8L, "customer@example.com", "hash", "Nguyễn An", null,
                UserRole.CUSTOMER, null, UserStatus.ACTIVE, false, LocalDateTime.now(), 1L);
    }

    private String event(UUID eventId) throws Exception {
        Map<String, Object> payload = Map.of(
                "orderId", 10L,
                "orderCode", "FR-261206-0010",
                "pickupCode", "A1B2C3",
                "customerId", 8L,
                "storeId", 2L,
                "totalAmount", 50000L,
                "pickupStart", "2026-12-06T15:05+07:00",
                "pickupEnd", "2026-12-06T17:05+07:00",
                "items", List.of(Map.of("batchId", 5L, "quantity", 2, "subtotal", 50000L)));
        EventEnvelope<Map<String, Object>> envelope = new EventEnvelope<>(
                eventId, MessagingNames.ORDER_PAYMENT_CONFIRMED_EVENT, 1, "Order", "10",
                3L, Instant.parse("2026-12-06T08:00:00Z"), UUID.randomUUID(), null, 8L, payload);
        return json.writeValueAsString(envelope);
    }
}
