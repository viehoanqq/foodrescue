package com.foodrescue.identity.infrastructure.messaging;

import com.foodrescue.buildingblocks.events.MessagingNames;
import java.util.Map;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfiguration {
    @Bean
    public TopicExchange foodrescueEvents() {
        return new TopicExchange(MessagingNames.EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange foodrescueDlx() {
        return new DirectExchange(MessagingNames.DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public RabbitTemplateCustomizer identityPublisherReturns() {
        return template -> template.setMandatory(true);
    }

    // Temporary durable catch-all until business consumers are migrated.
    @Bean
    public Queue migrationEvents() { return new Queue(MessagingNames.MIGRATION_QUEUE, true); }

    @Bean
    public Binding migrationBinding(Queue migrationEvents, TopicExchange foodrescueEvents) {
        return BindingBuilder.bind(migrationEvents).to(foodrescueEvents).with(MessagingNames.ALL_EVENTS_ROUTING_KEY);
    }

    @Bean
    public Queue identityAuditEvents() {
        return QueueBuilder.durable(MessagingNames.IDENTITY_AUDIT_QUEUE)
                .deadLetterExchange(MessagingNames.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(MessagingNames.AUDIT_ACTION_DEAD_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding identityAuditBinding(Queue identityAuditEvents, TopicExchange foodrescueEvents) {
        return BindingBuilder.bind(identityAuditEvents).to(foodrescueEvents).with(MessagingNames.AUDIT_ACTION_EVENT);
    }

    @Bean
    public Queue identityAuditDeadLetters() { return new Queue(MessagingNames.IDENTITY_AUDIT_DEAD_QUEUE, true); }

    @Bean
    public Binding identityAuditDeadBinding(Queue identityAuditDeadLetters, DirectExchange foodrescueDlx) {
        return BindingBuilder.bind(identityAuditDeadLetters).to(foodrescueDlx)
                .with(MessagingNames.AUDIT_ACTION_DEAD_ROUTING_KEY);
    }

    @Bean
    public Queue identityStoreStatus() {
        return QueueBuilder.durable(MessagingNames.IDENTITY_STORE_STATUS_QUEUE)
                .deadLetterExchange(MessagingNames.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(MessagingNames.IDENTITY_STORE_STATUS_QUEUE)
                .build();
    }

    @Bean
    public Binding identityStoreStatusBinding(Queue identityStoreStatus, TopicExchange foodrescueEvents) {
        return BindingBuilder.bind(identityStoreStatus).to(foodrescueEvents)
                .with(MessagingNames.STORE_STATUS_CHANGED_EVENT);
    }

    @Bean
    public Queue identityStoreStatusDeadLetters() {
        return new Queue(MessagingNames.IDENTITY_STORE_STATUS_DEAD_QUEUE, true);
    }

    @Bean
    public Binding identityStoreStatusDeadBinding(Queue identityStoreStatusDeadLetters, DirectExchange foodrescueDlx) {
        return BindingBuilder.bind(identityStoreStatusDeadLetters).to(foodrescueDlx)
                .with(MessagingNames.IDENTITY_STORE_STATUS_QUEUE);
    }

    @Bean
    public Queue identityStoreEmailNotifications() {
        return QueueBuilder.durable(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE)
                .deadLetterExchange(MessagingNames.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE)
                .build();
    }

    @Bean
    public Binding identityStoreEmailBinding(Queue identityStoreEmailNotifications, TopicExchange foodrescueEvents) {
        return BindingBuilder.bind(identityStoreEmailNotifications).to(foodrescueEvents)
                .with(MessagingNames.STORE_STATUS_CHANGED_EVENT);
    }

    @Bean
    public Queue identityStoreEmailDeadLetters() {
        return new Queue(MessagingNames.IDENTITY_STORE_EMAIL_DEAD_QUEUE, true);
    }

    @Bean
    public Binding identityStoreEmailDeadBinding(Queue identityStoreEmailDeadLetters, DirectExchange foodrescueDlx) {
        return BindingBuilder.bind(identityStoreEmailDeadLetters).to(foodrescueDlx)
                .with(MessagingNames.IDENTITY_STORE_EMAIL_QUEUE);
    }

    @Bean
    public Queue identityOrderPaymentEmailNotifications() {
        return QueueBuilder.durable(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE)
                .deadLetterExchange(MessagingNames.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE)
                .build();
    }

    @Bean
    public Binding identityOrderPaymentEmailBinding(
            Queue identityOrderPaymentEmailNotifications, TopicExchange foodrescueEvents) {
        return BindingBuilder.bind(identityOrderPaymentEmailNotifications).to(foodrescueEvents)
                .with(MessagingNames.ORDER_PAYMENT_CONFIRMED_EVENT);
    }

    @Bean
    public Queue identityOrderPaymentEmailDeadLetters() {
        return new Queue(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_DEAD_QUEUE, true);
    }

    @Bean
    public Binding identityOrderPaymentEmailDeadBinding(
            Queue identityOrderPaymentEmailDeadLetters, DirectExchange foodrescueDlx) {
        return BindingBuilder.bind(identityOrderPaymentEmailDeadLetters).to(foodrescueDlx)
                .with(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE);
    }

    @Bean
    public Queue identityOrderPaymentEmailRetryQueue() {
        return QueueBuilder.durable(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_RETRY_QUEUE)
                .withArguments(Map.of(
                        "x-message-ttl", 60_000,
                        "x-dead-letter-exchange", "",
                        "x-dead-letter-routing-key", MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_QUEUE))
                .build();
    }

    @Bean
    public Queue identityOrderPaymentEmailFailedQueue() {
        return new Queue(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_FAILED_QUEUE, true);
    }
}
