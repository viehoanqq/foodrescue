package com.foodrescue.catalog.application.port.out;

import com.foodrescue.catalog.domain.model.RescueBatch;
import java.util.List;
import java.util.Optional;

public interface IBatchStorePort {
    Long requireSingleStore(List<Long> batchIds);

    Optional<RescueBatch> findBatchById(Long batchId);
}
