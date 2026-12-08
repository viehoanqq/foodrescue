package com.foodrescue.catalog.infrastructure.adapter.out.persistence;

import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StockReservationItemEntity;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.StockReservationItemEntityId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ISpringDataStockReservationItemRepository
        extends JpaRepository<StockReservationItemEntity, StockReservationItemEntityId> {
    List<StockReservationItemEntity> findByReservationIdOrderByBatchId(UUID reservationId);
}
