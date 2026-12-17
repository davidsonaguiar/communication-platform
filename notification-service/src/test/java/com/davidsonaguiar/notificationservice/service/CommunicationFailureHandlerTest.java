package com.davidsonaguiar.notificationservice.service;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.domain.entity.CommunicationMessageEntity;
import com.davidsonaguiar.notificationservice.domain.repository.CommunicationMessageRepository;
import com.davidsonaguiar.notificationservice.webhook.WebhookNotificationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CommunicationFailureHandlerTest {

    @Test
    void shouldMarkMessageFailedAndNotifyWebhook() {
        CommunicationMessageRepository repository = mock(CommunicationMessageRepository.class);
        WebhookNotificationService webhookService = mock(WebhookNotificationService.class);
        CommunicationFailureHandler handler = new CommunicationFailureHandler(repository, webhookService);
        UUID messageId = UUID.randomUUID();
        CommunicationMessageEntity message = new CommunicationMessageEntity();
        message.setId(messageId);
        message.setState(CommunicationState.IN_PROGRESS);
        message.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
        message.setRetryCount(2);
        CommunicationDispatchEvent event = new CommunicationDispatchEvent(
                UUID.randomUUID(),
                "CommunicationDispatchCommand",
                messageId,
                MessageType.SMS,
                null,
                "SMS content",
                null,
                List.of(),
                List.of(),
                List.of(),
                OffsetDateTime.now(ZoneOffset.UTC)
        );
        when(repository.findById(messageId)).thenReturn(Optional.of(message));

        handler.markAsFailedAndNotify(event, "Simulated failure for testing");

        assertThat(message.getState()).isEqualTo(CommunicationState.FAILED);
        assertThat(message.getUpdatedAt()).isNotNull();
        assertThat(message.getRetryCount()).isEqualTo(2);
        verify(repository).save(message);
        ArgumentCaptor<com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse> responseCaptor =
                ArgumentCaptor.forClass(com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse.class);
        verify(webhookService).notifyStateChange(responseCaptor.capture());
        assertThat(responseCaptor.getValue().state()).isEqualTo(CommunicationState.FAILED);
        assertThat(responseCaptor.getValue().retryCount()).isEqualTo(2);
    }
}
