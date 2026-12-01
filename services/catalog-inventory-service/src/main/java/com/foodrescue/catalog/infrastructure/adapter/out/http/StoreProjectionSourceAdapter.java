package com.foodrescue.catalog.infrastructure.adapter.out.http;

import com.foodrescue.buildingblocks.http.InternalServiceClient;
import com.foodrescue.buildingblocks.http.InternalServiceException;
import com.foodrescue.catalog.application.port.out.IStoreProjectionSourcePort;
import com.foodrescue.catalog.domain.exception.CatalogException;
import com.foodrescue.catalog.domain.model.CatalogStore;
import com.foodrescue.catalog.domain.model.StoreProjectionPage;
import com.foodrescue.catalog.domain.model.enums.StoreProjectionStatus;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class StoreProjectionSourceAdapter implements IStoreProjectionSourcePort {
    private static final int PAGE_SIZE = 100;
    private final InternalServiceClient storeClient;

    public StoreProjectionSourceAdapter(@Value("${app.store-service-url}") String storeUrl,
            @Value("${app.internal-api-key}") String internalKey) {
        this.storeClient = new InternalServiceClient(URI.create(storeUrl), internalKey);
    }

    @Override
    public StoreProjectionPage findSnapshots(int page, int size) {
        if (page < 0 || size != PAGE_SIZE) throw new IllegalArgumentException("Invalid snapshot page request");
        SourcePage response;
        try {
            response = storeClient.get("/internal/stores/catalog-projection?page=" + page + "&size=" + size,
                    UUID.randomUUID(), SourcePage.class);
        } catch (InternalServiceException ex) {
            throw unavailable("Không thể lấy dữ liệu đồng bộ từ Store service");
        } catch (RestClientException ex) {
            throw unavailable("Không thể lấy dữ liệu đồng bộ từ Store service");
        }
        if (response == null || response.content() == null || response.page() != page
                || response.size() != size || response.totalPages() < 0 || response.totalPages() > 10_000) {
            throw unavailable("Store service trả dữ liệu đồng bộ không hợp lệ");
        }
        List<CatalogStore> content = response.content().stream().map(this::toCatalogStore).toList();
        return new StoreProjectionPage(content, response.page(), response.size(),
                response.totalElements(), response.totalPages());
    }

    private CatalogStore toCatalogStore(SourceSnapshot snapshot) {
        if (snapshot == null || snapshot.storeId() == null || snapshot.storeId() < 1
                || snapshot.ownerId() == null || snapshot.ownerId() < 1
                || snapshot.version() < 1 || snapshot.name() == null
                || snapshot.name().length() > 200 || snapshot.phone() == null || snapshot.phone().length() > 30
                || snapshot.address() == null || snapshot.latitude() == null || snapshot.longitude() == null
                || snapshot.rating() == null || snapshot.rating().signum() < 0
                || snapshot.rating().compareTo(BigDecimal.valueOf(5)) > 0 || snapshot.reviewCount() < 0
                || snapshot.changedAt() == null) {
            throw unavailable("Store service trả snapshot cửa hàng không hợp lệ");
        }
        if (snapshot.latitude().abs().compareTo(BigDecimal.valueOf(90)) > 0
                || snapshot.longitude().abs().compareTo(BigDecimal.valueOf(180)) > 0) {
            throw unavailable("Store service trả tọa độ cửa hàng không hợp lệ");
        }
        String status = StoreProjectionStatus.parseRequired(snapshot.status()).name();
        return new CatalogStore(snapshot.storeId(), snapshot.ownerId(), status, snapshot.latitude(),
                snapshot.longitude(), snapshot.version(), snapshot.name(), snapshot.description(),
                snapshot.phone(), snapshot.address(), snapshot.imageUrl(), snapshot.openTime(),
                snapshot.closeTime(), snapshot.rating(), snapshot.reviewCount(), snapshot.version());
    }

    private CatalogException unavailable(String message) {
        return new CatalogException(503, "DEPENDENCY_UNAVAILABLE", message);
    }

    private record SourcePage(List<SourceSnapshot> content, int page, int size, long totalElements,
            long totalPages) {}

    private record SourceSnapshot(Long storeId, Long ownerId, String status, String name,
            String description, String phone, String address, String imageUrl, BigDecimal latitude,
            BigDecimal longitude, LocalTime openTime, LocalTime closeTime, BigDecimal rating,
            long reviewCount, long version, Instant changedAt) {}
}
