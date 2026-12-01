package com.foodrescue.identity.infrastructure.messaging;

import com.foodrescue.buildingblocks.events.MessagingNames;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RabbitConfigurationTest {
    private final RabbitConfiguration config = new RabbitConfiguration();

    @Test
    void auditAndStoreStatusQueuesDeadLetterToFoodrescueDlx() {
        DirectExchange dlx = config.foodrescueDlx();
        Queue auditQueue = config.identityAuditEvents();
        Queue auditDlq = config.identityAuditDeadLetters();
        Binding auditDlqBinding = config.identityAuditDeadBinding(auditDlq, dlx);

        Queue storeQueue = config.identityStoreStatus();
        Queue storeDlq = config.identityStoreStatusDeadLetters();
        Binding storeDlqBinding = config.identityStoreStatusDeadBinding(storeDlq, dlx);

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
    }
}
