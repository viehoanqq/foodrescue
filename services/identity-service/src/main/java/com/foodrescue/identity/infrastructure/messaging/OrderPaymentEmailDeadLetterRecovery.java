package com.foodrescue.identity.infrastructure.messaging;

import com.foodrescue.buildingblocks.events.MessagingNames;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Re-drives failed order emails with a bounded delay, preserving exhausted messages for inspection. */
@Component
public class OrderPaymentEmailDeadLetterRecovery {
    private static final Logger log = LoggerFactory.getLogger(OrderPaymentEmailDeadLetterRecovery.class);
    private static final int MAX_REDRIVES = 5;
    private static final long PUBLISH_CONFIRM_TIMEOUT_MILLIS = 5_000;

    private final RabbitTemplate rabbit;
    private final long publishFailureBackoffMillis;

    public OrderPaymentEmailDeadLetterRecovery(
            RabbitTemplate rabbit,
            @Value("${app.messaging.order-email-recovery.publish-failure-backoff-ms:5000}")
                    long publishFailureBackoffMillis) {
        this.rabbit = rabbit;
        this.publishFailureBackoffMillis = publishFailureBackoffMillis;
    }

    @RabbitListener(queues = MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_DEAD_QUEUE, ackMode = "MANUAL")
    public void recover(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            publishNext(message);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            requeue(channel, deliveryTag);
            return;
        } catch (Exception ex) {
            log.error("Could not redrive order email dead letter; keeping it in the dead queue (deliveryTag={}, errorType={})",
                    deliveryTag, ex.getClass().getSimpleName());
            requeue(channel, deliveryTag);
            return;
        }

        channel.basicAck(deliveryTag, false);
    }

    private void publishNext(Message message) throws Exception {
        int redriveCount = redriveCount(message);
        String destination;
        if (redriveCount >= MAX_REDRIVES) {
            destination = MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_FAILED_QUEUE;
        } else {
            destination = MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_RETRY_QUEUE;
            message.getMessageProperties().setHeader(
                    MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_REDRIVE_COUNT_HEADER, redriveCount + 1);
        }

        CorrelationData correlation = new CorrelationData();
        rabbit.send("", destination, message, correlation);
        CorrelationData.Confirm confirm = correlation.getFuture()
                .get(PUBLISH_CONFIRM_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
        if (!confirm.isAck() || correlation.getReturned() != null) {
            throw new IllegalStateException("RabbitMQ did not confirm the recovery publish");
        }
    }

    private int redriveCount(Message message) {
        Object value = message.getMessageProperties().getHeaders()
                .get(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_REDRIVE_COUNT_HEADER);
        if (value == null) return 0;
        if (value instanceof Number number && number.intValue() >= 0) return number.intValue();
        return MAX_REDRIVES;
    }

    private void requeue(Channel channel, long deliveryTag) throws IOException {
        if (publishFailureBackoffMillis > 0) {
            try {
                Thread.sleep(publishFailureBackoffMillis);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        channel.basicNack(deliveryTag, false, true);
    }
}
