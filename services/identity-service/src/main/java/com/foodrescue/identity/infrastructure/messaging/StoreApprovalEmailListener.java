package com.foodrescue.identity.infrastructure.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.application.port.out.IEmailSenderPort;
import com.foodrescue.identity.domain.exception.IdentityException;
import com.foodrescue.identity.domain.model.UserAccount;
import com.foodrescue.identity.domain.model.enums.StoreProjectionStatus;
import com.foodrescue.identity.domain.repository.IUserRepository;
import com.foodrescue.identity.infrastructure.adapter.out.http.StoreDirectoryClient;
import com.foodrescue.identity.infrastructure.adapter.out.mail.StoreApprovalEmailTemplate;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataInboxRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.entity.InboxEventEntity;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dedicated consumer for store approval email notifications on {@code identity.store-email-notifications}.
 * Runs independently of role promotion so SMTP outages cannot roll back {@code STORE_OWNER} activation.
 */
@Component
public class StoreApprovalEmailListener {
    private static final Logger log = LoggerFactory.getLogger(StoreApprovalEmailListener.class);
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ObjectMapper json;
    private final ISpringDataInboxRepository inbox;
    private final IUserRepository users;
    private final StoreDirectoryClient storeDirectory;
    private final IEmailSenderPort emailSender;
    private final TransactionTemplate transactions;
    private final String frontendUrl;

    public StoreApprovalEmailListener(
            ObjectMapper json,
            ISpringDataInboxRepository inbox,
            IUserRepository users,
            StoreDirectoryClient storeDirectory,
            IEmailSenderPort emailSender,
            TransactionTemplate transactions,
            @Value("${app.frontend-url:https://sgu-foodrescue.vercel.app}") String frontendUrl) {
        this.json = json;
        this.inbox = inbox;
        this.users = users;
        this.storeDirectory = storeDirectory;
        this.emailSender = emailSender;
        this.transactions = transactions;
        this.frontendUrl = frontendUrl;
    }

    @RabbitListener(queues = MessagingNames.IDENTITY_STORE_EMAIL_QUEUE)
    public void receive(String message) {
        StoreStatusEvent event = StoreStatusEvent.parse(json, message);
        String eventId = event.eventId().toString();
        if (inbox.existsById(new InboxEventEntity.Key(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE, eventId))) {
            return;
        }
        if (event.status() != StoreProjectionStatus.APPROVED) {
            markProcessed(eventId);
            return;
        }

        UserAccount owner = users.findById(event.ownerId())
                .orElseThrow(() -> new IllegalStateException("Store owner does not exist"));

        var details = storeDirectory.findApprovedStore(event.storeId()).orElse(null);
        StoreApprovalEmailTemplate.EmailContent content = StoreApprovalEmailTemplate.build(
                new StoreApprovalEmailTemplate.Details(
                        event.storeId(),
                        details != null ? details.name() : null,
                        details != null ? details.address() : null,
                        details != null ? details.phone() : null,
                        details != null ? details.openHours() : null,
                        owner.fullName(),
                        owner.email(),
                        event.commissionRate(),
                        event.changedAt(),
                        frontendUrl));

        try {
            emailSender.ensureConfigured();
            emailSender.sendHtml(owner.email(), content.subject(), content.plainText(), content.html());
        } catch (IdentityException ex) {
            if ("EMAIL_NOT_CONFIGURED".equals(ex.code())) {
                log.info("Skipping store approval email for storeId={} because SMTP is not configured", event.storeId());
            } else {
                throw ex;
            }
        }
        markProcessed(eventId);
    }

    private void markProcessed(String eventId) {
        transactions.executeWithoutResult(status -> inbox.insertIfAbsent(
                MessagingNames.IDENTITY_STORE_EMAIL_QUEUE, eventId, LocalDateTime.now(VIETNAM_ZONE)));
    }
}
