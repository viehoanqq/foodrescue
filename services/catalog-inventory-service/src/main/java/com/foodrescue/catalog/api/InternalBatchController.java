package com.foodrescue.catalog.api;

import com.foodrescue.buildingblocks.http.InternalKeyVerifier;
import com.foodrescue.catalog.application.usecase.BatchStoreUseCase;
import com.foodrescue.catalog.domain.model.RescueBatch;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/batches")
public class InternalBatchController {
    private final BatchStoreUseCase batches;
    private final InternalKeyVerifier verifier;

    public InternalBatchController(BatchStoreUseCase batches, @Value("${app.internal-api-key}") String key) {
        this.batches = batches;
        this.verifier = new InternalKeyVerifier(key);
    }

    @GetMapping("/{id}")
    public InternalBatchResponse getById(@RequestHeader("X-Internal-Key") String key, @PathVariable Long id) {
        verifier.verify(key);
        return InternalBatchResponse.from(batches.getById(id));
    }

    @PostMapping("/checkout-store")
    public CheckoutStoreResponse checkoutStore(@RequestHeader("X-Internal-Key") String key,
                                                @RequestBody CheckoutStoreRequest request) {
        verifier.verify(key);
        return new CheckoutStoreResponse(batches.requireSingleStore(request.batchIds()));
    }

    public record InternalBatchResponse(
            Long id,
            Long storeId,
            Long categoryId,
            String title,
            BigDecimal originalPrice,
            BigDecimal rescuePrice,
            int quantity,
            int remainingQuantity,
            LocalDateTime pickupStart,
            LocalDateTime pickupEnd,
            String status,
            long aggregateVersion,
            boolean deleted) {
        static InternalBatchResponse from(RescueBatch batch) {
            return new InternalBatchResponse(
                    batch.id(),
                    batch.storeId(),
                    batch.categoryId(),
                    batch.title(),
                    batch.originalPrice(),
                    batch.rescuePrice(),
                    batch.quantity(),
                    batch.remainingQuantity(),
                    batch.pickupStart(),
                    batch.pickupEnd(),
                    batch.status() != null ? batch.status().name() : null,
                    batch.version(),
                    batch.deleted());
        }
    }

    public record CheckoutStoreRequest(List<Long> batchIds) {}
    public record CheckoutStoreResponse(Long storeId) {}
}
