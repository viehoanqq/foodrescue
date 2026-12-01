package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StoreProjectionEntity;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ISpringDataStoreProjectionRepository extends JpaRepository<StoreProjectionEntity, Long> {
    Optional<StoreProjectionEntity> findByOwnerId(Long ownerId);

    List<StoreProjectionEntity> findByStatusOrderByStoreIdAsc(StoreProjectionStatus status);

    List<StoreProjectionEntity> findByStoreIdInAndStatus(Collection<Long> storeIds,
            StoreProjectionStatus status);

    @Query("""
            SELECT CASE WHEN COUNT(projection) > 0 THEN true ELSE false END
            FROM StoreProjectionEntity projection
            WHERE projection.profileVersion < projection.aggregateVersion
               OR projection.profileVersion = 0
            """)
    boolean hasIncompleteProfileSnapshots();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StoreProjectionEntity> findForUpdateByStoreId(Long storeId);
}
