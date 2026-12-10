package com.foodrescue.identity.infrastructure.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.application.port.out.IEmailSenderPort;
import com.foodrescue.identity.domain.exception.IdentityException;
import com.foodrescue.identity.domain.model.UserAccount;
import com.foodrescue.identity.domain.repository.IUserRepository;
import com.foodrescue.identity.infrastructure.adapter.out.mail.OrderPaymentEmailTemplate;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.ISpringDataInboxRepository;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.entity.InboxEventEntity;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Sends the customer a receipt after the order service confirms payment. */
@Component
public class OrderPaymentEmailListener {
    private static final Logger log = LoggerFactory.getLogger(OrderPaymentEmailListener.class);
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ObjectMapper json;
    private final ISpringDataInboxRepository inbox;
    private final IUserRepository users;
    private final IEmailSenderPort emailSender;
    private final TransactionTemplate transactions;
    private final String frontendUrl;

    public OrderPaymentEmailListener(
            ObjectMapper json,
            ISpringDataInboxRepository inbox,
            IUserRepository users,
            IEmailSenderPort emailSender,
            TransactionTemplate transactions,
            @Value("${app.frontend-url:https://sgu-foodrescue.vercel.app}") String frontendUrl) {
        this.json = json;
        this.inbox = inbox;
        this.users = users;
        this.emailSender = emailSender;
        this.transactions = transactions;
        this.frontendUrl = frontendUrl;
    }

    @RabbitListener(queues = MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE)
    public void receive(String message) {
        Confirmation event = parse(message);
        InboxEventEntity.Key inboxKey = new InboxEventEntity.Key(
                MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE, event.eventId().toString());
        if (inbox.existsById(inboxKey)) {
            return;
        }

        UserAccount customer = users.findById(event.customerId()).orElse(null);
        if (customer == null || customer.isDeleted()) {
            log.warn("Skipping payment confirmation email for orderId={} because customerId={} is unavailable",
                    event.orderId(), event.customerId());
            markProcessed(event.eventId());
            return;
        }

        OrderPaymentEmailTemplate.EmailContent content = OrderPaymentEmailTemplate.build(
                new OrderPaymentEmailTemplate.Details(
                        customer.email(),
                        customer.fullName(),
                        event.orderId(),
                        event.orderCode(),
                        event.pickupCode(),
                        event.storeId(),
                        event.totalAmount(),
                        event.pickupStart(),
                        event.pickupEnd(),
                        event.items(),
                        frontendUrl));
        try {
            emailSender.ensureConfigured();
            emailSender.sendHtml(customer.email(), content.subject(), content.plainText(), content.html());
        } catch (IdentityException ex) {
            if (!"EMAIL_NOT_CONFIGURED".equals(ex.code())) {
                throw ex;
            }
            log.info("Skipping payment confirmation email for orderId={} because SMTP is not configured",
                    event.orderId());
        }
        markProcessed(event.eventId());
    }

    private Confirmation parse(String message) {
        try {
            JsonNode envelope = json.readTree(message);
            JsonNode payload = envelope.path("payload");
            UUID eventId = UUID.fromString(envelope.path("eventId").asText());
            long orderId = payload.path("orderId").asLong(-1);
            long customerId = payload.path("customerId").asLong(-1);
            long storeId = payload.path("storeId").asLong(-1);
            long totalAmount = payload.path("totalAmount").asLong(-1);
            String orderCode = payload.path("orderCode").asText();
            String pickupCode = payload.path("pickupCode").asText();
            String pickupStart = payload.path("pickupStart").asText();
            String pickupEnd = payload.path("pickupEnd").asText();
            if (!MessagingNames.ORDER_PAYMENT_CONFIRMED_EVENT.equals(envelope.path("eventType").asText())
                    || !"Order".equals(envelope.path("aggregateType").asText())
                    || !Long.toString(orderId).equals(envelope.path("aggregateId").asText())
                    || envelope.path("aggregateVersion").asLong() <= 0
                    || orderId <= 0 || customerId <= 0 || storeId <= 0 || totalAmount <= 0
                    || orderCode.isBlank() || pickupCode.isBlank()
                    || pickupStart.isBlank() || pickupEnd.isBlank()
                    || !payload.path("items").isArray()) {
                throw new IllegalArgumentException("Invalid order payment confirmation payload");
            }
            OffsetDateTime.parse(pickupStart);
            OffsetDateTime.parse(pickupEnd);

            List<OrderPaymentEmailTemplate.Item> items = new ArrayList<>();
            for (JsonNode item : payload.path("items")) {
                long batchId = item.path("batchId").asLong(-1);
                int quantity = item.path("quantity").asInt(-1);
                long subtotal = item.path("subtotal").asLong(-1);
                if (batchId <= 0 || quantity <= 0 || subtotal < 0) {
                    throw new IllegalArgumentException("Invalid order item in payment confirmation payload");
                }
                items.add(new OrderPaymentEmailTemplate.Item(batchId, quantity, subtotal));
            }
            return new Confirmation(eventId, orderId, customerId, storeId, totalAmount,
                    orderCode, pickupCode, pickupStart, pickupEnd, items);
        } catch (JsonProcessingException | IllegalArgumentException | DateTimeParseException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid order payment confirmation event", ex);
        }
    }

    private void markProcessed(UUID eventId) {
        transactions.executeWithoutResult(status -> inbox.insertIfAbsent(
                MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE, eventId.toString(), LocalDateTime.now(VIETNAM_ZONE)));
    }

    private record Confirmation(UUID eventId, long orderId, long customerId, long storeId, long totalAmount,
                               String orderCode, String pickupCode, String pickupStart, String pickupEnd,
                               List<OrderPaymentEmailTemplate.Item> items) {}
}
