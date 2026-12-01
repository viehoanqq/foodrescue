package com.foodrescue.catalog.infrastructure.messaging.outbox;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodrescue.buildingblocks.events.MessagingNames;
import com.foodrescue.catalog.infrastructure.adapter.out.persistence.entity.OutboxEventEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.time.Instant;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

class OutboxPublisherTest {
    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final Query selectQuery = mock(Query.class);
    private final Query updateQuery = mock(Query.class);
    private final ObjectMapper mapper = new ObjectMapper();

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

        when(entityManager.createNativeQuery(anyString(), eq(OutboxEventEntity.class))).thenReturn(selectQuery);
        when(selectQuery.setParameter(anyString(), any())).thenReturn(selectQuery);

        when(entityManager.createNativeQuery(anyString())).thenReturn(updateQuery);
        when(updateQuery.setParameter(anyString(), any())).thenReturn(updateQuery);
        when(updateQuery.executeUpdate()).thenReturn(1);

        publisher = new OutboxPublisher(rabbit, transactions);
        ReflectionTestUtils.setField(publisher, "entityManager", entityManager);
    }

    @Test
    void constructorEnablesMandatoryDelivery() {
        verify(rabbit).setMandatory(true);
    }

    @Test
    void publishMarksPublishedWhenConfirmedWithoutReturn() throws Exception {
        UUID eventId = UUID.randomUUID();
        OutboxEventEntity row = new OutboxEventEntity(eventId, "RescueBatch", "5", 2L,
                MessagingNames.CATALOG_BATCH_CANCELLED_EVENT, 1, mapper.readTree("{\"batchId\":5}"), Instant.now());
        when(selectQuery.getResultList()).thenReturn(List.of(row));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE),
                eq(MessagingNames.CATALOG_BATCH_CANCELLED_EVENT), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(updateQuery).setParameter(eq("publishedAt"), any());
        verify(updateQuery).setParameter("eventId", eventId);
    }

    @Test
    void publishSchedulesRetryWhenBrokerReturnsUnroutableMessage() throws Exception {
        UUID eventId = UUID.randomUUID();
        OutboxEventEntity row = new OutboxEventEntity(eventId, "RescueBatch", "5", 2L,
                MessagingNames.CATALOG_BATCH_CANCELLED_EVENT, 1, mapper.readTree("{\"batchId\":5}"), Instant.now());
        when(selectQuery.getResultList()).thenReturn(List.of(row));
        doAnswer(inv -> {
            CorrelationData cd = inv.getArgument(4);
            cd.setReturned(new ReturnedMessage(new Message(new byte[0]), 312, "NO_ROUTE",
                    MessagingNames.EVENTS_EXCHANGE, MessagingNames.CATALOG_BATCH_CANCELLED_EVENT));
            cd.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq(MessagingNames.EVENTS_EXCHANGE),
                eq(MessagingNames.CATALOG_BATCH_CANCELLED_EVENT), any(Object.class),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        publisher.publish();

        verify(updateQuery).setParameter("attempts", 1);
        verify(updateQuery).setParameter(eq("nextAttemptAt"), any());
        verify(updateQuery).setParameter("eventId", eventId);
    }
}
