package com.foodrescue.order.infrastructure.adapter.out.http;

import com.foodrescue.buildingblocks.http.InternalServiceClient;
import com.foodrescue.order.application.port.out.IBatchDirectoryPort;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BatchDirectoryAdapter implements IBatchDirectoryPort {
    private static final Logger log = LoggerFactory.getLogger(BatchDirectoryAdapter.class);
    private final InternalServiceClient client;

    public BatchDirectoryAdapter(@Value("${app.catalog-service-url:http://catalog-inventory-service:8084}") String url,
                                 @Value("${app.internal-api-key:}") String key) {
        this.client = new InternalServiceClient(URI.create(url), key);
    }

    @Override
    public Map<Long, BatchDetails> findDetails(List<Long> batchIds) {
        if (batchIds == null || batchIds.isEmpty()) return Map.of();
        Map<Long, BatchDetails> result = new java.util.HashMap<>();
        for (int start = 0; start < batchIds.size(); start += 100) {
            List<Long> group = batchIds.subList(start, Math.min(start + 100, batchIds.size()));
            try {
                BatchDetailsResponse response = client.post("/internal/batches/details", new BatchDetailsRequest(group),
                        UUID.randomUUID(), BatchDetailsResponse.class);
                if (response != null && response.batches() != null) {
                    result.putAll(response.batches().stream().collect(Collectors.toMap(BatchSummary::id,
                            batch -> new BatchDetails(batch.title(), batch.imageUrl()), (first, ignored) -> first)));
                }
            } catch (Exception ex) {
                log.warn("Cannot fetch batch details: {}", ex.getMessage());
            }
        }
        return result;
    }

    private record BatchDetailsRequest(List<Long> ids) {}
    private record BatchDetailsResponse(List<BatchSummary> batches) {}
    private record BatchSummary(Long id, Long storeId, Long categoryId, String title, String imageUrl,
                                BigDecimal originalPrice, BigDecimal rescuePrice, int quantity,
                                int remainingQuantity, LocalDateTime pickupStart, LocalDateTime pickupEnd,
                                String status, long aggregateVersion, boolean deleted) {}
}
