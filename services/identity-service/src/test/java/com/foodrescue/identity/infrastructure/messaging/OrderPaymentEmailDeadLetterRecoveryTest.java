package com.foodrescue.identity.infrastructure.messaging;

import com.foodrescue.buildingblocks.events.MessagingNames;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OrderPaymentEmailDeadLetterRecoveryTest {
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final Channel channel = mock(Channel.class);
    private final OrderPaymentEmailDeadLetterRecovery recovery =
            new OrderPaymentEmailDeadLetterRecovery(rabbit, 0);

    @Test
    void deadLetterIsSentToDelayedRetryAndAcknowledgedAfterBrokerConfirm() throws Exception {
        confirmPublish();
        Message message = messageWithRedriveCount(null);

        recovery.recover(message, channel);

        verify(rabbit).send(eq(""), eq(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_RETRY_QUEUE),
                same(message), any(CorrelationData.class));
        assertEquals(1, message.getMessageProperties().getHeaders()
                .get(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_REDRIVE_COUNT_HEADER));
        verify(channel).basicAck(17L, false);
        verify(channel, never()).basicNack(anyLong(), anyBoolean(), anyBoolean());
    }

    @Test
    void exhaustedDeadLetterIsPreservedInFailedQueue() throws Exception {
        confirmPublish();
        Message message = messageWithRedriveCount(5);

        recovery.recover(message, channel);

        verify(rabbit).send(eq(""), eq(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_FAILED_QUEUE),
                same(message), any(CorrelationData.class));
        verify(channel).basicAck(17L, false);
    }

    @Test
    void unconfirmedRepublishRequeuesTheSourceMessage() throws Exception {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(false, "nack"));
            return null;
        }).when(rabbit).send(eq(""), eq(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_RETRY_QUEUE),
                any(Message.class), any(CorrelationData.class));
        Message message = messageWithRedriveCount(null);

        recovery.recover(message, channel);

        verify(channel).basicNack(17L, false, true);
        verify(channel, never()).basicAck(anyLong(), anyBoolean());
    }

    private void confirmPublish() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
    }

    private Message messageWithRedriveCount(Integer count) {
        MessageProperties properties = new MessageProperties();
        properties.setDeliveryTag(17L);
        if (count != null) {
            properties.setHeader(MessagingNames.IDENTITY_ORDER_PAYMENT_EMAIL_REDRIVE_COUNT_HEADER, count);
        }
        return new Message("{\"eventId\":\"safe-test-event\"}".getBytes(), properties);
    }
}
