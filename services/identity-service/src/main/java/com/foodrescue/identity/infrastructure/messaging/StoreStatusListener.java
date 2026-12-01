package com.foodrescue.identity.infrastructure.messaging;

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
import java.time.ZoneId;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class StoreStatusListener {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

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
        StoreStatusEvent event = StoreStatusEvent.parse(json, message);
        int inserted = inbox.insertIfAbsent(MessagingNames.IDENTITY_STORE_STATUS_QUEUE,
                event.eventId().toString(), LocalDateTime.now(VIETNAM_ZONE));
        if (inserted == 0) return;
        int created = storeStatuses.insertIfAbsent(event.storeId(), event.ownerId(),
                event.status().name(), event.version());
        int advanced = created == 0 ? storeStatuses.advanceIfNewer(event.storeId(), event.ownerId(),
                event.status().name(), event.version()) : 0;
        if (event.status() == StoreProjectionStatus.REJECTED) return;
        UserAccount old = users.findById(event.ownerId())
                .orElseThrow(() -> new IllegalStateException("Store owner does not exist"));
        if (event.status() == StoreProjectionStatus.LOCKED) {
            if (created + advanced > 0 && old.role() == UserRole.STORE_OWNER) {
                users.save(new UserAccount(old.id(), old.email(), old.passwordHash(), old.fullName(), old.phone(),
                        old.role(), old.storeId(), old.status(), old.mustChangePassword(), old.createdAt(),
                        old.tokenVersion() + 1, old.address(), old.latitude(), old.longitude(), old.googleSub()));
                userEntities.incrementStaffTokenVersions(event.storeId());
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
