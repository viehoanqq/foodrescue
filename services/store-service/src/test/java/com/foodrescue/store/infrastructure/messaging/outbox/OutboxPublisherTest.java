package com.foodrescue.store.infrastructure.messaging.outbox;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.buildingblocks.events.MessagingNames;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxPublisherTest {
    private final JpaOutboxRepository outbox = mock(JpaOutboxRepository.class);
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private OutboxPublisher publisher;

    @BeforeEach
    void setUp() {
        when(transactions.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(mock(TransactionStatus.class));
        });
        publisher = new OutboxPublisher(outbox, rabbit, transactions);
    }

    @Test
    void constructorEnablesMandatoryDelivery() {
        verify(rabbit).setMandatory(true);
    }

    @Test
    void publishMarksPublishedWhenStoreStatusEventConfirmedWithoutReturn() {
        String eventId = UUID.randomUUID().toString();
        var pending = new JpaOutboxRepository.PendingEvent(
                eventId, MessagingNames.STORE_STATUS_CHANGED_EVENT, "{\"storeId\":7}", 1, "token-1");
        when(outbox.claimBatch(20, 180)).thenReturn(List.of(pending));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE),
                eq(MessagingNames.STORE_STATUS_CHANGED_EVENT), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(outbox).markPublished(pending);
        verify(outbox, never()).markFailed(any(), anyInt(), anyString());
    }

    @Test
    void publishSchedulesBackoffRetryWhenBrokerReturnsUnroutableMessage() {
        String eventId = UUID.randomUUID().toString();
        var pending = new JpaOutboxRepository.PendingEvent(
                eventId, MessagingNames.STORE_STATUS_CHANGED_EVENT, "{\"storeId\":7}", 1, "token-2");
        when(outbox.claimBatch(20, 180)).thenReturn(List.of(pending));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.setReturned(new ReturnedMessage(new Message(new byte[0]), 312, "NO_ROUTE",
                    MessagingNames.EVENTS_EXCHANGE, MessagingNames.STORE_STATUS_CHANGED_EVENT));
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE),
                eq(MessagingNames.STORE_STATUS_CHANGED_EVENT), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(outbox).markFailed(eq(pending), eq(2), anyString());
        verify(outbox, never()).markPublished(any());
    }

    @Test
    void publishSchedulesBackoffRetryWhenBrokerNacks() {
        String eventId = UUID.randomUUID().toString();
        var pending = new JpaOutboxRepository.PendingEvent(
                eventId, MessagingNames.STORE_STATUS_CHANGED_EVENT, "{\"storeId\":7}", 2, "token-3");
        when(outbox.claimBatch(20, 180)).thenReturn(List.of(pending));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(false, "nack"));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE),
                eq(MessagingNames.STORE_STATUS_CHANGED_EVENT), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(outbox).markFailed(eq(pending), eq(4), anyString());
        verify(outbox, never()).markPublished(any());
    }
}
