package com.davidsonaguiar.outboxrelayservice.worker;

import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.outboxrelayservice.domain.entity.OutboxEventEntity;
import com.davidsonaguiar.outboxrelayservice.domain.enums.OutboxStatus;
import com.davidsonaguiar.outboxrelayservice.domain.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OutboxPollingRelayTest {

    private OutboxEventRepository outboxRepository;
    private KafkaTemplate<String, CommunicationDispatchEvent> kafkaTemplate;
    private OutboxPollingRelay relay;

    @BeforeEach
    void setUp() {
        outboxRepository = mock(OutboxEventRepository.class);
        kafkaTemplate = mock(KafkaTemplate.class);
        relay = new OutboxPollingRelay(outboxRepository, kafkaTemplate);
        ReflectionTestUtils.setField(relay, "topicName", "tmf681.communication.dispatch");
        ReflectionTestUtils.setField(relay, "batchSize", 50);
        ReflectionTestUtils.setField(relay, "maxRetries", 5);
    }

    @Test
    void shouldSkipEmptyBatch() {
        when(outboxRepository.findPendingEventsForUpdate(50)).thenReturn(List.of());

        relay.relayPendingEvents();

        verify(kafkaTemplate, never()).send(any(), any(), any());
    }

    @Test
    void shouldMarkEventPublishedAfterSuccessfulSend() {
        UUID aggregateId = UUID.randomUUID();
        OutboxEventEntity event = pendingEvent(aggregateId);
        when(outboxRepository.findPendingEventsForUpdate(50)).thenReturn(List.of(event));
        when(kafkaTemplate.send(eq("tmf681.communication.dispatch"), eq(aggregateId.toString()), eq(event.getPayload())))
                .thenReturn(CompletableFuture.completedFuture(null));

        relay.relayPendingEvents();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isNotNull();
    }

    @Test
    void shouldIncrementRetryCountAfterFailedSend() {
        UUID aggregateId = UUID.randomUUID();
        OutboxEventEntity event = pendingEvent(aggregateId);
        when(outboxRepository.findPendingEventsForUpdate(50)).thenReturn(List.of(event));
        CompletableFuture<Object> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new IllegalStateException("Kafka unavailable"));
        when(kafkaTemplate.send(eq("tmf681.communication.dispatch"), eq(aggregateId.toString()), eq(event.getPayload())))
                .thenReturn((CompletableFuture) failedFuture);

        relay.relayPendingEvents();

        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
    }

    @Test
    void shouldMarkEventFailedAtRetryLimit() {
        UUID aggregateId = UUID.randomUUID();
        OutboxEventEntity event = pendingEvent(aggregateId);
        event.setRetryCount(4);
        when(outboxRepository.findPendingEventsForUpdate(50)).thenReturn(List.of(event));
        CompletableFuture<Object> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new IllegalStateException("Kafka unavailable"));
        when(kafkaTemplate.send(eq("tmf681.communication.dispatch"), eq(aggregateId.toString()), eq(event.getPayload())))
                .thenReturn((CompletableFuture) failedFuture);

        relay.relayPendingEvents();

        assertThat(event.getRetryCount()).isEqualTo(5);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.FAILED);
    }

    private OutboxEventEntity pendingEvent(UUID aggregateId) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        CommunicationDispatchEvent payload = new CommunicationDispatchEvent(
                UUID.randomUUID(),
                "CommunicationDispatchCommand",
                aggregateId,
                null,
                "Subject",
                "Content",
                null,
                List.of(),
                List.of(),
                List.of(),
                now
        );
        return OutboxEventEntity.builder()
                .id(UUID.randomUUID())
                .aggregateType("CommunicationMessage")
                .aggregateId(aggregateId)
                .eventType("CommunicationDispatchCommand")
                .payload(payload)
                .status(OutboxStatus.PENDING)
                .availableAt(now)
                .retryCount(0)
                .createdAt(now)
                .build();
    }
}
