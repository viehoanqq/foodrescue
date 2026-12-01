package com.foodrescue.catalog.application.port.out;

import com.foodrescue.catalog.domain.model.RescueBatch;
import com.foodrescue.catalog.domain.model.StockMovement;
import com.foodrescue.catalog.domain.model.enums.BatchStatus;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface IBatchManagementRepository {
    Page<RescueBatch> findByStore(Long storeId, BatchStatus status, String keyword, Pageable pageable);
    Page<RescueBatch> findAdminByStore(Long storeId, Pageable pageable);
    Page<RescueBatch> findAllAdmin(Pageable pageable);
    Optional<RescueBatch> findForUpdate(Long storeId, Long batchId);
    Optional<RescueBatch> findForRead(Long storeId, Long batchId);
    Optional<RescueBatch> findForClone(Long storeId, Long batchId);
    Optional<RescueBatch> findAdminForUpdate(Long batchId);
    boolean activeCategoryExists(Long storeId, Long categoryId);
    boolean categoryBelongsToStore(Long storeId, Long categoryId);
    boolean hasBlockingReservations(Long batchId);
    RescueBatch save(RescueBatch batch);
    void appendMovement(StockMovement movement);
    Page<StockMovement> movements(Long batchId, Pageable pageable);
    int expireAvailableBatches(LocalDateTime now);
}
