package com.foodrescue.catalog.application.usecase;

import com.foodrescue.catalog.application.port.out.IBatchStorePort;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.RescueBatch;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class BatchStoreUseCase {
    private final IBatchStorePort batches;

    public BatchStoreUseCase(IBatchStorePort batches) {
        this.batches = batches;
    }

    public Long requireSingleStore(List<Long> batchIds) {
        return batches.requireSingleStore(batchIds);
    }

    public RescueBatch getById(Long batchId) {
        return batches.findBatchById(batchId)
                .orElseThrow(() -> CatalogException.notFound("BATCH_NOT_FOUND", "Không tìm thấy túi giải cứu"));
    }
}
