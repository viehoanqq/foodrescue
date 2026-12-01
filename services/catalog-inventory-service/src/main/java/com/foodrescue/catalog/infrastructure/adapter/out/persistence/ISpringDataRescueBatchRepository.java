package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.RescueBatchEntity;
import com.foodrescue.catalog.domain.model.enums.BatchStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ISpringDataRescueBatchRepository extends JpaRepository<RescueBatchEntity, Long> {
    boolean existsByCategoryId(Long categoryId);

    List<RescueBatchEntity> findByStoreIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long storeId);

    Page<RescueBatchEntity> findByStoreIdOrderByCreatedAtDesc(Long storeId, Pageable pageable);

    @Query(value = """
            SELECT batch FROM RescueBatchEntity batch
            WHERE batch.storeId = :storeId
              AND (:status IS NULL OR batch.status = :status)
              AND (:keyword IS NULL OR LOWER(batch.title) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY batch.createdAt DESC, batch.id DESC
            """,
            countQuery = """
            SELECT COUNT(batch) FROM RescueBatchEntity batch
            WHERE batch.storeId = :storeId
              AND (:status IS NULL OR batch.status = :status)
              AND (:keyword IS NULL OR LOWER(batch.title) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<RescueBatchEntity> searchStoreBatches(@Param("storeId") Long storeId,
            @Param("status") BatchStatus status, @Param("keyword") String keyword, Pageable pageable);

    Page<RescueBatchEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RescueBatchEntity> findForUpdateByIdAndStoreIdAndDeletedAtIsNull(Long id, Long storeId);

    Optional<RescueBatchEntity> findByIdAndStoreIdAndDeletedAtIsNull(Long id, Long storeId);

    Optional<RescueBatchEntity> findByIdAndStoreId(Long id, Long storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RescueBatchEntity> findForUpdateByIdAndDeletedAtIsNull(Long id);

    boolean existsByIdAndStoreIdAndDeletedAtIsNull(Long id, Long storeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE RescueBatchEntity batch
            SET batch.status = :expiredStatus,
                batch.aggregateVersion = batch.aggregateVersion + 1
            WHERE batch.status IN :activeStatuses
              AND batch.pickupEnd <= :now
              AND batch.deletedAt IS NULL
            """)
    int expireAvailableOrSoldOut(@Param("activeStatuses") Collection<BatchStatus> activeStatuses,
            @Param("expiredStatus") BatchStatus expiredStatus, @Param("now") LocalDateTime now);

}
