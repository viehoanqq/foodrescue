package com.foodrescue.order.infrastructure.adapter.out.http;

import com.foodrescue.buildingblocks.http.InternalServiceClient;
import com.foodrescue.order.application.port.out.ICustomerDirectoryPort;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CustomerDirectoryAdapter implements ICustomerDirectoryPort {
    private static final Logger log = LoggerFactory.getLogger(CustomerDirectoryAdapter.class);
    private final InternalServiceClient client;

    public CustomerDirectoryAdapter(@Value("${app.identity-service-url:http://identity-service:8082}") String url,
                                    @Value("${app.internal-api-key:}") String key) {
        this.client = new InternalServiceClient(URI.create(url), key);
    }

    @Override
    public CustomerContact findContact(Long customerId) {
        return findContacts(List.of(customerId)).get(customerId);
    }

    @Override
    public Map<Long, CustomerContact> findContacts(List<Long> customerIds) {
        if (customerIds == null || customerIds.isEmpty()) return Map.of();
        try {
            UserContacts response = client.post("/internal/users/contacts", new UserContactsRequest(customerIds),
                    UUID.randomUUID(), UserContacts.class);
            if (response == null || response.contacts() == null) return Map.of();
            return response.contacts().stream().collect(Collectors.toMap(UserContact::userId,
                    user -> new CustomerContact(user.fullName(), user.phone()), (first, ignored) -> first));
        } catch (Exception ex) {
            log.warn("Cannot fetch customer contacts: {}", ex.getMessage());
            return Map.of();
        }
    }

    private record UserContactsRequest(List<Long> ids) {}
    private record UserContacts(List<UserContact> contacts) {}
    private record UserContact(Long userId, String fullName, String phone) {}
}
