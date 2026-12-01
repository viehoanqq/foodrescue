package com.foodrescue.store.infrastructure.adapter.out.persistence;

import com.foodrescue.buildingblocks.events.EventEnvelope;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.store.application.port.out.IOutboxPort;
import com.foodrescue.store.domain.model.StoreProjectionSnapshot;
import com.foodrescue.store.infrastructure.adapter.out.persistence.entity.StoreEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class StoreProfileEventPublisher {
    private final IOutboxPort outbox;
    private final IJpaReviewRepository reviews;

    public StoreProfileEventPublisher(IOutboxPort outbox, IJpaReviewRepository reviews) {
        this.outbox = outbox;
        this.reviews = reviews;
    }

    public StoreProjectionSnapshot snapshot(StoreEntity store) {
        Double average = reviews.averageRating(store.getId());
        BigDecimal rating = average == null ? BigDecimal.ZERO
                : BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP);
        return new StoreProjectionSnapshot(store.getId(), store.getOwnerId(), store.getStatus().name(),
                store.getName(), store.getDescription(), store.getPhone(), store.getAddress(),
                store.getImageUrl(), store.getLatitude(), store.getLongitude(), store.getOpenTime(),
                store.getCloseTime(), rating, reviews.countByStoreId(store.getId()),
                store.getAggregateVersion(), Instant.now());
    }

    public void publishSnapshot(StoreEntity store, Long actorId, UUID correlationId) {
        StoreProjectionSnapshot snapshot = snapshot(store);
        outbox.append(EventEnvelope.create(MessagingNames.STORE_PROFILE_CHANGED_EVENT, "Store",
                store.getId().toString(), store.getAggregateVersion(), correlationId, null, actorId, snapshot));
    }
}
