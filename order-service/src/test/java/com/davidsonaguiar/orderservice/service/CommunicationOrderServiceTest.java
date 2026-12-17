package com.davidsonaguiar.orderservice.service;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessagePatchRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.orderservice.api.exception.ResourceNotFoundException;
import com.davidsonaguiar.orderservice.domain.entity.CommunicationMessageEntity;
import com.davidsonaguiar.orderservice.domain.entity.OutboxEventEntity;
import com.davidsonaguiar.orderservice.domain.enums.OutboxStatus;
import com.davidsonaguiar.orderservice.domain.repository.CommunicationMessageRepository;
import com.davidsonaguiar.orderservice.domain.repository.OutboxEventRepository;
import com.davidsonaguiar.orderservice.validation.ChannelValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommunicationOrderServiceTest {

    private CommunicationMessageRepository messageRepository;
    private OutboxEventRepository outboxRepository;
    private ChannelValidator channelValidator;
    private CommunicationOrderService service;

    @BeforeEach
    void setUp() {
        messageRepository = mock(CommunicationMessageRepository.class);
        outboxRepository = mock(OutboxEventRepository.class);
        channelValidator = mock(ChannelValidator.class);
        service = new CommunicationOrderService(messageRepository, outboxRepository, channelValidator);
    }

    @Test
    void shouldReturnExistingMessageForRepeatedIdempotencyKey() {
        UUID messageId = UUID.randomUUID();
        CommunicationMessageEntity existing = entity(messageId, CommunicationState.INITIAL);
        existing.setIdempotencyKey("same-key");
        when(messageRepository.findByIdempotencyKey("same-key")).thenReturn(Optional.of(existing));

        var response = service.createMessage(emailRequest(), "same-key");

        assertThat(response.id()).isEqualTo(messageId);
        verify(messageRepository, never()).save(any(CommunicationMessageEntity.class));
        verify(outboxRepository, never()).save(any());
    }

    @Test
    void shouldCancelInitialMessageAndPersistCancelEvent() {
        UUID messageId = UUID.randomUUID();
        CommunicationMessageEntity message = entity(messageId, CommunicationState.INITIAL);
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(message));
        when(outboxRepository.cancelPendingByAggregateId(any(UUID.class), any()))
                .thenReturn(2);

        var response = service.patchMessage(
                messageId,
                new CommunicationMessagePatchRequest(CommunicationState.CANCELLED, null, null)
        );

        assertThat(response.state()).isEqualTo(CommunicationState.CANCELLED);
        assertThat(message.getState()).isEqualTo(CommunicationState.CANCELLED);
        verify(messageRepository).save(message);
        verify(outboxRepository).save(any());
    }

    @Test
    void shouldRejectCancellationOfCompletedMessage() {
        UUID messageId = UUID.randomUUID();
        CommunicationMessageEntity message = entity(messageId, CommunicationState.COMPLETED);
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(message));

        assertThatThrownBy(() -> service.patchMessage(
                messageId,
                new CommunicationMessagePatchRequest(CommunicationState.CANCELLED, null, null)
        )).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("atual");
    }

    @Test
    void shouldPrepareFailedMessageForManualRetryAndEnqueueDispatchCommand() {
        UUID messageId = UUID.randomUUID();
        CommunicationMessageEntity message = entity(messageId, CommunicationState.FAILED);
        message.setFailureReason("Gateway unavailable");
        message.setFailedAt(OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        message.setRetryCount(2);
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(message));

        var response = service.retryFailedMessage(messageId);

        assertThat(response.state()).isEqualTo(CommunicationState.INITIAL);
        assertThat(response.failureReason()).isNull();
        assertThat(response.failedAt()).isNull();
        assertThat(response.retryCount()).isEqualTo(3);
        assertThat(message.getUpdatedAt()).isAfter(message.getCreatedAt());
        verify(messageRepository).save(message);

        ArgumentCaptor<OutboxEventEntity> eventCaptor = ArgumentCaptor.forClass(OutboxEventEntity.class);
        verify(outboxRepository).save(eventCaptor.capture());
        OutboxEventEntity event = eventCaptor.getValue();
        assertThat(event.getAggregateId()).isEqualTo(messageId);
        assertThat(event.getEventType()).isEqualTo("CommunicationDispatchCommand");
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getPayload().communicationMessageId()).isEqualTo(messageId);
    }

    @Test
    void shouldRejectManualRetryWhenMessageIsNotFailed() {
        UUID messageId = UUID.randomUUID();
        when(messageRepository.findById(messageId))
                .thenReturn(Optional.of(entity(messageId, CommunicationState.INITIAL)));

        assertThatThrownBy(() -> service.retryFailedMessage(messageId))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("failed");

        verify(messageRepository, never()).save(any(CommunicationMessageEntity.class));
        verify(outboxRepository, never()).save(any(OutboxEventEntity.class));
    }

    @Test
    void shouldReturnNotFoundWhenRetryingUnknownMessage() {
        UUID messageId = UUID.randomUUID();
        when(messageRepository.findById(messageId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.retryFailedMessage(messageId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(messageId.toString());

        verify(messageRepository, never()).save(any(CommunicationMessageEntity.class));
        verify(outboxRepository, never()).save(any(OutboxEventEntity.class));
    }

    private CommunicationMessageEntity entity(UUID id, CommunicationState state) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return CommunicationMessageEntity.builder()
                .id(id)
                .href("/tmf-api/communicationManagement/v4/communicationMessage/" + id)
                .state(state)
                .messageType(MessageType.EMAIL)
                .subject("Subject")
                .content("Content")
                .receivers(List.of(new Receiver("receiver", "Receiver", "receiver@example.com", null)))
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private CommunicationMessageRequest emailRequest() {
        return new CommunicationMessageRequest(
                "Description",
                MessageType.EMAIL,
                "1",
                "Subject",
                "Content",
                null,
                null,
                List.of(new Receiver("receiver", "Receiver", "receiver@example.com", null)),
                null,
                null,
                null,
                null
        );
    }
}
