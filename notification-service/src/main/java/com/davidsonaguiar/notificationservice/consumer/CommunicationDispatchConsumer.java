package com.davidsonaguiar.notificationservice.consumer;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.notificationservice.dispatcher.ChannelDispatcher;
import com.davidsonaguiar.notificationservice.domain.entity.CommunicationMessageEntity;
import com.davidsonaguiar.notificationservice.domain.repository.CommunicationMessageRepository;
import com.davidsonaguiar.notificationservice.service.CommunicationFailureHandler;
import com.davidsonaguiar.notificationservice.webhook.WebhookNotificationService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.retrytopic.TopicSuffixingStrategy;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class CommunicationDispatchConsumer {

    private final CommunicationMessageRepository messageRepository;
    private final WebhookNotificationService webhookNotificationService;
    private final CommunicationFailureHandler failureHandler;
    private final List<ChannelDispatcher> dispatcherList;
    private Map<MessageType, ChannelDispatcher> dispatchers;

    @PostConstruct
    void init() {
        this.dispatchers = dispatcherList.stream()
                .collect(Collectors.toMap(ChannelDispatcher::supportedType, Function.identity()));
    }

    @RetryableTopic(
            attempts = "4",
            backOff = @BackOff(delay = 2000, multiplier = 2.0, maxDelay = 10000),
            dltTopicSuffix = ".DLT",
            topicSuffixingStrategy = TopicSuffixingStrategy.SUFFIX_WITH_INDEX_VALUE,
            numPartitions = "3",
            replicationFactor = "1",
            exclude = {IllegalArgumentException.class, UnsupportedOperationException.class}
    )
    @KafkaListener(topics = "${app.kafka.topic}")
    @Transactional
    public void consume(
            CommunicationDispatchEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String receivedTopic) {

        log.info("Consumindo evento | tópico={} | eventType={} | eventId={} | communicationMessageId={} | canal={}",
                receivedTopic, event.eventType(), event.eventId(), event.communicationMessageId(), event.messageType());

        if (WebhookNotificationService.EVENT_CREATE.equals(event.eventType())
                || WebhookNotificationService.EVENT_DELETE.equals(event.eventType())) {
            webhookNotificationService.notifyEvent(event.eventType(), toResponseFromEvent(event));
            return;
        }

        CommunicationMessageEntity message = messageRepository.findById(event.communicationMessageId())
                .orElseThrow(() -> new IllegalStateException(
                        "CommunicationMessage não encontrada no banco: " + event.communicationMessageId()));

        if (message.getState() == CommunicationState.COMPLETED || message.getState() == CommunicationState.FAILED) {
            log.warn("Mensagem {} já finalizada (state={}). Ignorando duplicata.", message.getId(), message.getState());
            return;
        }

        if (message.getState() == CommunicationState.CANCELLED) {
            log.info("Mensagem {} foi cancelada (state=CANCELLED). Disparando webhook e encerrando.", message.getId());
            webhookNotificationService.notifyStateChange(toResponse(message, event));
            return;
        }

        if (message.getState() == CommunicationState.INITIAL) {
            message.setState(CommunicationState.IN_PROGRESS);
            message.setUpdatedAt(OffsetDateTime.now(ZoneOffset.UTC));
            webhookNotificationService.notifyStateChange(toResponse(message, event));
        }

        ChannelDispatcher dispatcher = dispatchers.get(event.messageType());
        if (dispatcher == null) {
            throw new UnsupportedOperationException("Canal sem despachante registrado: " + event.messageType());
        }

        dispatcher.dispatch(event);

        OffsetDateTime sentAt = OffsetDateTime.now(ZoneOffset.UTC);
        message.setState(CommunicationState.COMPLETED);
        message.setSendTime(sentAt);
        message.setUpdatedAt(sentAt);

        webhookNotificationService.notifyStateChange(toResponse(message, event));
    }

    @DltHandler
    public void handleDlt(
            CommunicationDispatchEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String dltTopic,
            @Header(name = KafkaHeaders.EXCEPTION_MESSAGE, required = false) String errorMessage) {

        log.error("[DLT] Mensagem esgotou todas as tentativas | tópico={} | communicationMessageId={} | erro={}",
                dltTopic, event.communicationMessageId(), errorMessage);

        failureHandler.markAsFailedAndNotify(event, errorMessage);
    }

    private CommunicationMessageResponse toResponseFromEvent(CommunicationDispatchEvent event) {
        CommunicationState inferredState = WebhookNotificationService.EVENT_CREATE.equals(event.eventType())
                ? CommunicationState.INITIAL
                : CommunicationState.CANCELLED;

        return new CommunicationMessageResponse(
                event.communicationMessageId(),
                "/tmf-api/communicationManagement/v4/communicationMessage/" + event.communicationMessageId(),
                inferredState,
                null,
                event.messageType(),
                null,
                event.subject(),
                event.content(),
                null,
                null,
                event.sender(),
                event.receivers(),
                event.characteristics(),
                event.attachments(),
                null,
                null,
                null,
                "CommunicationMessage"
        );
    }

    private CommunicationMessageResponse toResponse(
            CommunicationMessageEntity entity,
            CommunicationDispatchEvent event) {

        return new CommunicationMessageResponse(
                entity.getId(),
                "/tmf-api/communicationManagement/v4/communicationMessage/" + entity.getId(),
                entity.getState(),
                null,
                event.messageType(),
                null,
                event.subject(),
                event.content(),
                null,
                entity.getSendTime(),
                event.sender(),
                event.receivers(),
                event.characteristics(),
                event.attachments(),
                entity.getFailureReason(),
                entity.getFailedAt(),
                entity.getRetryCount(),
                "CommunicationMessage"
        );
    }
}