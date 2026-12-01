package com.foodrescue.identity.infrastructure.messaging.outbox;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.identity.infrastructure.adapter.out.persistence.JpaOutboxRepository;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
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
        doAnswer(inv -> {
            Consumer<TransactionStatus> action = inv.getArgument(0);
            action.accept(mock(TransactionStatus.class));
            return null;
        }).when(transactions).executeWithoutResult(any());

        publisher = new OutboxPublisher(outbox, rabbit, transactions);
    }

    @Test
    void constructorEnablesMandatoryDelivery() {
        verify(rabbit).setMandatory(true);
    }

    @Test
    void publishMarksPublishedWhenConfirmedWithoutReturn() {
        String eventId = UUID.randomUUID().toString();
        when(outbox.claimBatch(30)).thenReturn(List.of(
                new JpaOutboxRepository.PendingEvent(eventId, "identity.user-updated.v1", "{\"userId\":1}", 0)));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE), eq("identity.user-updated.v1"),
                any(Object.class), any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(outbox).markPublished(eventId);
        verify(outbox, never()).markFailed(anyString(), anyInt(), anyLong(), anyString());
    }

    @Test
    void publishSchedulesRetryWhenBrokerReturnsUnroutableMessage() {
        String eventId = UUID.randomUUID().toString();
        when(outbox.claimBatch(30)).thenReturn(List.of(
                new JpaOutboxRepository.PendingEvent(eventId, "identity.user-updated.v1", "{\"userId\":1}", 0)));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.setReturned(new ReturnedMessage(new Message(new byte[0]), 312, "NO_ROUTE",
                    MessagingNames.EVENTS_EXCHANGE, "identity.user-updated.v1"));
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE), eq("identity.user-updated.v1"),
                any(Object.class), any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(outbox).markFailed(eq(eventId), eq(1), eq(2L), anyString());
        verify(outbox, never()).markPublished(anyString());
    }

    @Test
    void publishSchedulesRetryWhenBrokerNacks() {
        String eventId = UUID.randomUUID().toString();
        when(outbox.claimBatch(30)).thenReturn(List.of(
                new JpaOutboxRepository.PendingEvent(eventId, "identity.user-updated.v1", "{\"userId\":1}", 1)));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(false, "nack"));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE), eq("identity.user-updated.v1"),
                any(Object.class), any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(outbox).markFailed(eq(eventId), eq(2), eq(4L), anyString());
        verify(outbox, never()).markPublished(anyString());
    }
}
