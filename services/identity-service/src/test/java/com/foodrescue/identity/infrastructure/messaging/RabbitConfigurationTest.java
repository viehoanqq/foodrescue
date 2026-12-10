package com.foodrescue.identity.infrastructure.messaging;

import com.foodrescue.buildingblocks.events.MessagingNames;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RabbitConfigurationTest {
    private final RabbitConfiguration config = new RabbitConfiguration();

    @Test
    void auditStoreStatusAndStoreEmailQueuesDeadLetterToFoodrescueDlx() {
        TopicExchange events = config.foodrescueEvents();
        DirectExchange dlx = config.foodrescueDlx();
        Queue auditQueue = config.identityAuditEvents();
        Queue auditDlq = config.identityAuditDeadLetters();
        Binding auditDlqBinding = config.identityAuditDeadBinding(auditDlq, dlx);

        Queue storeQueue = config.identityStoreStatus();
        Queue storeDlq = config.identityStoreStatusDeadLetters();
        Binding storeDlqBinding = config.identityStoreStatusDeadBinding(storeDlq, dlx);

        Queue emailQueue = config.identityStoreEmailNotifications();
        Binding emailBinding = config.identityStoreEmailBinding(emailQueue, events);
        Queue emailDlq = config.identityStoreEmailDeadLetters();
        Binding emailDlqBinding = config.identityStoreEmailDeadBinding(emailDlq, dlx);

        Queue orderEmailQueue = config.identityOrderPaymentEmailNotifications();
        Binding orderEmailBinding = config.identityOrderPaymentEmailBinding(orderEmailQueue, events);
        Queue orderEmailDlq = config.identityOrderPaymentEmailDeadLetters();
        Binding orderEmailDlqBinding = config.identityOrderPaymentEmailDeadBinding(orderEmailDlq, dlx);
        Queue orderEmailRetryQueue = config.identityOrderPaymentEmailRetryQueue();
        Queue orderEmailFailedQueue = config.identityOrderPaymentEmailFailedQueue();

        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, dlx.getName());

        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, auditQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals(MessagingNames.AUDIT_ACTION_DEAD_ROUTING_KEY,
                auditQueue.getArguments().get("x-dead-letter-routing-key"));
        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, auditDlqBinding.getExchange());
        assertEquals(MessagingNames.IDENTITY_AUDIT_DEAD_QUEUE, auditDlqBinding.getDestination());
        assertEquals(MessagingNames.AUDIT_ACTION_DEAD_ROUTING_KEY, auditDlqBinding.getRoutingKey());

        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, storeQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals(MessagingNames.IDENTITY_STORE_STATUS_QUEUE,
                storeQueue.getArguments().get("x-dead-letter-routing-key"));
        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, storeDlqBinding.getExchange());
        assertEquals(MessagingNames.IDENTITY_STORE_STATUS_DEAD_QUEUE, storeDlqBinding.getDestination());
        assertEquals(MessagingNames.IDENTITY_STORE_STATUS_QUEUE, storeDlqBinding.getRoutingKey());

        assertEquals(MessagingNames.EVENTS_EXCHANGE, emailBinding.getExchange());
        assertEquals(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE, emailBinding.getDestination());
        assertEquals(MessagingNames.STORE_STATUS_CHANGED_EVENT, emailBinding.getRoutingKey());
        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, emailQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE,
                emailQueue.getArguments().get("x-dead-letter-routing-key"));
        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, emailDlqBinding.getExchange());
        assertEquals(MessagingNames.IDENTITY_STORE_EMAIL_DEAD_QUEUE, emailDlqBinding.getDestination());
        assertEquals(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE, emailDlqBinding.getRoutingKey());

        assertEquals(MessagingNames.EVENTS_EXCHANGE, orderEmailBinding.getExchange());
        assertEquals(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE, orderEmailBinding.getDestination());
        assertEquals(MessagingNames.ORDER_PAYMENT_CONFIRMED_EVENT, orderEmailBinding.getRoutingKey());
        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE,
                orderEmailQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE,
                orderEmailQueue.getArguments().get("x-dead-letter-routing-key"));
        assertEquals(MessagingNames.DEAD_LETTER_EXCHANGE, orderEmailDlqBinding.getExchange());
        assertEquals(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_DEAD_QUEUE, orderEmailDlqBinding.getDestination());
        assertEquals(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE, orderEmailDlqBinding.getRoutingKey());
        assertEquals(60_000, orderEmailRetryQueue.getArguments().get("x-message-ttl"));
        assertEquals("", orderEmailRetryQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE,
                orderEmailRetryQueue.getArguments().get("x-dead-letter-routing-key"));
        assertEquals(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_FAILED_QUEUE, orderEmailFailedQueue.getName());
    }
}
