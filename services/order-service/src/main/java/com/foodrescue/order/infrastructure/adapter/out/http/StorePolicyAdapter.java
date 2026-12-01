package com.foodrescue.order.infrastructure.adapter.out.http;

import com.foodrescue.buildingblocks.http.InternalServiceClient;
import com.foodrescue.buildingblocks.http.InternalServiceException;
import com.foodrescue.order.application.port.out.IStorePolicyPort;
import com.foodrescue.order.domain.exception.OrderException;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class StorePolicyAdapter implements IStorePolicyPort {
    private static final Logger log = LoggerFactory.getLogger(StorePolicyAdapter.class);
    private final InternalServiceClient client;

    public StorePolicyAdapter(@Value("${app.store-service-url:http://store-service:8083}") String url,
                              @Value("${app.internal-api-key:}") String key) {
        this.client = new InternalServiceClient(URI.create(url), key);
    }

    @Override
    public StoreCheckoutPolicy getPolicy(Long storeId) {
        try {
            return client.get("/internal/stores/" + storeId + "/checkout-policy", UUID.randomUUID(), StoreCheckoutPolicy.class);
        } catch (Exception ex) {
            log.warn("Cannot fetch store policy for storeId={}: {}", storeId, ex.getMessage());
            throw new IllegalStateException("Cannot verify store checkout policy", ex);
        }
    }

    @Override
    public Optional<Long> findStoreIdByOwnerId(Long ownerId) {
        try {
            StoreOwnerResponse response = client.get(
                    "/internal/stores/by-owner/" + ownerId, UUID.randomUUID(), StoreOwnerResponse.class);
            if (response == null || response.storeId() == null || response.storeId() < 1
                    || response.ownerId() == null || !ownerId.equals(response.ownerId())) {
                throw new OrderException("DEPENDENCY_UNAVAILABLE", "Store service trả dữ liệu cửa hàng không hợp lệ", 503);
            }
            return Optional.of(response.storeId());
        } catch (InternalServiceException ex) {
            if (ex.status() == 404) {
                return Optional.empty();
            }
            throw new OrderException("DEPENDENCY_UNAVAILABLE", "Không thể tra cứu cửa hàng từ Store service", 503);
        } catch (RestClientException ex) {
            throw new OrderException("DEPENDENCY_UNAVAILABLE", "Không thể kết nối Store service", 503);
        }
    }

    private record StoreOwnerResponse(Long storeId, Long ownerId, String status, Long version) {}
}
