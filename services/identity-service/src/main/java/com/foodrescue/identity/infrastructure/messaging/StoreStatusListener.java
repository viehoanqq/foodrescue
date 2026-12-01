package com.foodrescue.identity.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.domain.model.UserAccount;
import com.foodrescue.identity.domain.model.enums.StoreProjectionStatus;
import com.foodrescue.identity.domain.model.enums.UserRole;
import com.foodrescue.identity.domain.model.enums.UserStatus;
import com.foodrescue.identity.domain.repository.IUserRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataInboxRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataStoreStatusRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataUserRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class StoreStatusListener {
    private final ObjectMapper json;
    private final ISpringDataInboxRepository inbox;
    private final ISpringDataStoreStatusRepository storeStatuses;
    private final ISpringDataUserRepository userEntities;
    private final IUserRepository users;

    public StoreStatusListener(ObjectMapper json, ISpringDataInboxRepository inbox,
            ISpringDataStoreStatusRepository storeStatuses, ISpringDataUserRepository userEntities,
            IUserRepository users) {
        this.json = json; this.inbox = inbox; this.storeStatuses = storeStatuses;
        this.userEntities = userEntities; this.users = users;
    }

    @RabbitListener(queues = MessagingNames.IDENTITY_STORE_STATUS_QUEUE)
    @Transactional
    public void receive(String message) {
        UUID eventId;
        long storeId;
        long ownerId;
        long version;
        StoreProjectionStatus projectionStatus;
        try {
            var event = json.readTree(message);
            if (!MessagingNames.STORE_STATUS_CHANGED_EVENT.equals(event.path("eventType").asText()))
                throw new IllegalArgumentException("Unsupported store event");
            eventId = UUID.fromString(event.path("eventId").asText());
            var payload = event.path("payload");
            storeId = payload.path("storeId").asLong();
            ownerId = payload.path("ownerId").asLong();
            version = payload.path("version").asLong();
            projectionStatus = StoreProjectionStatus.tryParse(payload.path("status").asText()).orElse(null);
            if (storeId <= 0 || ownerId <= 0 || version <= 0
                    || version != event.path("aggregateVersion").asLong()
                    || !"Store".equals(event.path("aggregateType").asText())
                    || !Long.toString(storeId).equals(event.path("aggregateId").asText())
                    || projectionStatus == null)
                throw new IllegalArgumentException("Invalid store status payload");
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid store status event", ex);
        }
        int inserted = inbox.insertIfAbsent(MessagingNames.IDENTITY_STORE_STATUS_QUEUE,
                eventId.toString(), LocalDateTime.now());
        if (inserted == 0) return;
        int created = storeStatuses.insertIfAbsent(storeId, ownerId, projectionStatus.name(), version);
        int advanced = created == 0 ? storeStatuses.advanceIfNewer(storeId, ownerId, projectionStatus.name(), version) : 0;
        if (projectionStatus == StoreProjectionStatus.REJECTED) return;
        UserAccount old = users.findById(ownerId)
                .orElseThrow(() -> new IllegalStateException("Store owner does not exist"));
        if (projectionStatus == StoreProjectionStatus.LOCKED) {
            if (created + advanced > 0 && old.role() == UserRole.STORE_OWNER) {
                users.save(new UserAccount(old.id(), old.email(), old.passwordHash(), old.fullName(), old.phone(),
                        old.role(), old.storeId(), old.status(), old.mustChangePassword(), old.createdAt(),
                        old.tokenVersion() + 1, old.address(), old.latitude(), old.longitude(), old.googleSub()));
                userEntities.incrementStaffTokenVersions(storeId);
            }
            return;
        }
        // users.store_id is reserved for STORE_STAFF by the database constraint.
        if (old.role() == UserRole.STORE_OWNER && old.storeId() == null) return;
        if (old.role() != UserRole.CUSTOMER || old.status() != UserStatus.ACTIVE)
            throw new IllegalStateException("Store owner is not an active customer");
        users.save(new UserAccount(old.id(), old.email(), old.passwordHash(), old.fullName(), old.phone(),
                UserRole.STORE_OWNER, null, old.status(), old.mustChangePassword(), old.createdAt(),
                old.tokenVersion() + 1, old.address(), old.latitude(), old.longitude(), old.googleSub()));
    }
}
