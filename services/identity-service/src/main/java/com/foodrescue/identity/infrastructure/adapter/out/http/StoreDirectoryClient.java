package com.foodrescue.identity.infrastructure.adapter.out.http;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Best-effort lookup of public store profile details for transactional emails. */
@Component
public class StoreDirectoryClient {
    private static final Logger log = LoggerFactory.getLogger(StoreDirectoryClient.class);

    private final RestClient client;

    public StoreDirectoryClient(@Value("${app.store-service-url:http://localhost:8083}") String storeUrl) {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build());
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.client = RestClient.builder().baseUrl(storeUrl).requestFactory(factory).build();
    }

    public Optional<StoreDetails> findApprovedStore(long storeId) {
        try {
            StoreDetailResponse response = client.get()
                    .uri("/api/stores/{id}", storeId)
                    .retrieve()
                    .body(StoreDetailResponse.class);
            if (response == null || response.name() == null || response.name().isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new StoreDetails(
                    response.name(),
                    response.address(),
                    response.phone(),
                    formatHours(response.openTime(), response.closeTime())));
        } catch (RuntimeException ex) {
            log.debug("Could not enrich store approval email with store details for storeId={}: {}", storeId, ex.getMessage());
            return Optional.empty();
        }
    }

    private static String formatHours(String openTime, String closeTime) {
        if (openTime == null || openTime.isBlank() || closeTime == null || closeTime.isBlank()) {
            return null;
        }
        String open = openTime.length() >= 5 ? openTime.substring(0, 5) : openTime;
        String close = closeTime.length() >= 5 ? closeTime.substring(0, 5) : closeTime;
        return open + " – " + close;
    }

    private record StoreDetailResponse(Long id, String name, String phone, String address, String openTime, String closeTime) {}

    public record StoreDetails(String name, String address, String phone, String openHours) {}
}
