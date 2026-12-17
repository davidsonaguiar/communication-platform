package com.davidsonaguiar.notificationservice.service;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.domain.repository.CommunicationMessageRepository;
import com.davidsonaguiar.notificationservice.webhook.WebhookNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommunicationFailureHandler {

    private final CommunicationMessageRepository messageRepository;
    private final WebhookNotificationService webhookNotificationService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markAsFailedAndNotify(CommunicationDispatchEvent event, String errorMessage) {
        messageRepository.findById(event.communicationMessageId()).ifPresent(message -> {
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

            message.setState(CommunicationState.FAILED);
            message.setFailureReason(errorMessage != null ? errorMessage : "Erro desconhecido ao processar na DLT.");
            message.setFailedAt(now);
            message.setUpdatedAt(now);
            messageRepository.save(message);

            CommunicationMessageResponse response = new CommunicationMessageResponse(
                    message.getId(),
                    "/tmf-api/communicationManagement/v4/communicationMessage/" + message.getId(),
                    CommunicationState.FAILED,
                    null,
                    event.messageType(),
                    null,
                    event.subject(),
                    event.content(),
                    null,
                    message.getSendTime(),
                    event.sender(),
                    event.receivers(),
                    event.characteristics(),
                    event.attachments(),
                    message.getFailureReason(),
                    message.getFailedAt(),
                    message.getRetryCount(),
                    "CommunicationMessage"
            );

            webhookNotificationService.notifyStateChange(response);
            log.info("[DLT-HANDLER] CommunicationMessage {} marcada como FAILED e webhook disparado. Motivo: {}",
                    message.getId(), message.getFailureReason());
        });
    }
}