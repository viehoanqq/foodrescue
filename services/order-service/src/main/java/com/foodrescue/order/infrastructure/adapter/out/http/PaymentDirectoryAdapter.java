package com.foodrescue.order.infrastructure.adapter.out.http;

import com.foodrescue.buildingblocks.http.InternalServiceClient;
import com.foodrescue.order.application.port.out.IPaymentDirectoryPort;
import java.net.URI;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PaymentDirectoryAdapter implements IPaymentDirectoryPort {
    private static final Logger log = LoggerFactory.getLogger(PaymentDirectoryAdapter.class);
    private final InternalServiceClient client;

    public PaymentDirectoryAdapter(@Value("${app.finance-service-url:http://payment-finance-service:8086}") String url,
                                  @Value("${app.internal-api-key:}") String key) {
        client = new InternalServiceClient(URI.create(url), key);
    }

    @Override
    public String findPaymentMethod(Long orderId) {
        if (orderId == null) return null;
        try {
            PaymentStatusResponse response = client.get("/internal/payments/orders/" + orderId + "/status",
                    UUID.randomUUID(), PaymentStatusResponse.class);
            return response == null ? null : response.paymentMethod();
        } catch (Exception ex) {
            log.warn("Cannot fetch payment method for orderId={}: {}", orderId, ex.getMessage());
            return null;
        }
    }

    private record PaymentStatusResponse(String paymentMethod) {}
}
