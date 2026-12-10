package com.foodrescue.identity.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.application.port.out.IEmailSenderPort;
import com.foodrescue.identity.domain.exception.IdentityException;
import com.foodrescue.identity.domain.model.UserAccount;
import com.foodrescue.identity.domain.model.enums.UserRole;
import com.foodrescue.identity.domain.model.enums.UserStatus;
import com.foodrescue.identity.domain.repository.IUserRepository;
import com.foodrescue.identity.infrastructure.adapter.out.http.StoreDirectoryClient;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataInboxRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.entity.InboxEventEntity;
import java.time.LocalDateTime;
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

class StoreApprovalEmailListenerTest {
    private final ObjectMapper json = new ObjectMapper();
    private final ISpringDataInboxRepository inbox = mock(ISpringDataInboxRepository.class);
    private final IUserRepository users = mock(IUserRepository.class);
    private final StoreDirectoryClient storeDirectory = mock(StoreDirectoryClient.class);
    private final IEmailSenderPort emailSender = mock(IEmailSenderPort.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);

    private StoreApprovalEmailListener listener;

    @BeforeEach
    void setUp() {
        doAnswer(inv -> {
            Consumer<TransactionStatus> action = inv.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactions).executeWithoutResult(any());
        when(inbox.existsById(any(InboxEventEntity.Key.class))).thenReturn(false);
        listener = new StoreApprovalEmailListener(
                json, inbox, users, storeDirectory, emailSender, transactions, "https://sgu-foodrescue.vercel.app");
    }

    @Test
    void sendsApprovalHtmlEmailWithStoreInfoAndRecordsInbox() {
        UUID eventId = UUID.randomUUID();
        when(users.findById(5L)).thenReturn(Optional.of(ownerAccount()));
        when(storeDirectory.findApprovedStore(7L)).thenReturn(Optional.of(
                new StoreDirectoryClient.StoreDetails("Bánh Mì Xanh", "12 Nguyễn Huệ", "0909000111", "08:00 – 20:00")));

        listener.receive(event(eventId, "APPROVED", 2));

        ArgumentCaptor<String> subject = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> plain = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> html = ArgumentCaptor.forClass(String.class);
        verify(emailSender).ensureConfigured();
        verify(emailSender).sendHtml(eq("owner@example.com"), subject.capture(), plain.capture(), html.capture());
        assertTrue(subject.getValue().contains("Bánh Mì Xanh"));
        assertTrue(html.getValue().contains("Bánh Mì Xanh"));
        assertTrue(html.getValue().contains("15%"));
        assertTrue(html.getValue().contains("STORE_OWNER"));
        assertTrue(html.getValue().contains("https://sgu-foodrescue.vercel.app/store/login"));
        assertTrue(plain.getValue().contains("12 Nguyễn Huệ"));

        verify(inbox).insertIfAbsent(eq(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE), eq(eventId.toString()), any());
    }

    @Test
    void duplicateEventSkipsStoreLookupAndEmail() {
        UUID eventId = UUID.randomUUID();
        when(inbox.existsById(new InboxEventEntity.Key(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE, eventId.toString())))
                .thenReturn(true);

        listener.receive(event(eventId, "APPROVED", 2));

        verifyNoInteractions(users, storeDirectory, emailSender);
        verify(inbox, never()).insertIfAbsent(anyString(), anyString(), any());
    }

    @Test
    void nonApprovedStatusMarksInboxWithoutSendingEmail() {
        UUID eventId = UUID.randomUUID();

        listener.receive(event(eventId, "REJECTED", 2));
        verify(inbox).insertIfAbsent(eq(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE), eq(eventId.toString()), any());
        verifyNoInteractions(users, storeDirectory, emailSender);
    }

    @Test
    void unconfiguredSmtpMarksInboxWithoutFailingConsumer() {
        UUID eventId = UUID.randomUUID();
        when(users.findById(5L)).thenReturn(Optional.of(ownerAccount()));
        when(storeDirectory.findApprovedStore(7L)).thenReturn(Optional.empty());
        doThrow(new IdentityException(503, "EMAIL_NOT_CONFIGURED", "Chưa cấu hình dịch vụ email"))
                .when(emailSender).ensureConfigured();

        listener.receive(event(eventId, "APPROVED", 2));

        verify(emailSender, never()).sendHtml(anyString(), anyString(), anyString(), anyString());
        verify(inbox).insertIfAbsent(eq(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE), eq(eventId.toString()), any());
    }

    @Test
    void transientMailFailurePropagatesBeforeMarkingInboxSoSpringCanRetry() {
        UUID eventId = UUID.randomUUID();
        when(users.findById(5L)).thenReturn(Optional.of(ownerAccount()));
        when(storeDirectory.findApprovedStore(7L)).thenReturn(Optional.empty());
        doThrow(new IdentityException(503, "EMAIL_SEND_FAILED", "SMTP down"))
                .when(emailSender).sendHtml(anyString(), anyString(), anyString(), anyString());

        IdentityException ex = assertThrows(IdentityException.class,
                () -> listener.receive(event(eventId, "APPROVED", 2)));

        assertEquals("EMAIL_SEND_FAILED", ex.code());
        verify(inbox, never()).insertIfAbsent(anyString(), anyString(), any());
    }

    @Test
    void invalidPayloadRejectsWithoutRequeueOrSideEffects() {
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener.receive("{\"eventId\":\"" + UUID.randomUUID() + "\",\"eventType\":\"other.v1\"}"));
        verifyNoInteractions(inbox, users, storeDirectory, emailSender);
    }

    private UserAccount ownerAccount() {
        return new UserAccount(5L, "owner@example.com", "hash", "Chủ Quán", "0912345678",
                UserRole.STORE_OWNER, null, UserStatus.ACTIVE, false, LocalDateTime.now(), 2L);
    }

    private String event(UUID eventId, String status, long version) {
        return "{\"eventId\":\"" + eventId + "\",\"eventType\":\"store.status-changed.v1\","
                + "\"aggregateType\":\"Store\",\"aggregateId\":\"7\",\"aggregateVersion\":" + version
                + ",\"occurredAt\":\"2026-12-01T06:00:00Z\","
                + "\"payload\":{\"storeId\":7,\"ownerId\":5,\"status\":\"" + status
                + "\",\"commissionRate\":15.00,\"version\":" + version
                + ",\"changedAt\":\"2026-12-01T06:00:00Z\"}}";
    }
}
