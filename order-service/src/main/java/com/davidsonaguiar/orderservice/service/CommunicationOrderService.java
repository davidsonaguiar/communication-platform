package com.davidsonaguiar.orderservice.service;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.orderservice.api.exception.ResourceNotFoundException;
import com.davidsonaguiar.orderservice.domain.entity.CommunicationMessageEntity;
import com.davidsonaguiar.orderservice.domain.entity.OutboxEventEntity;
import com.davidsonaguiar.orderservice.domain.enums.OutboxStatus;
import com.davidsonaguiar.orderservice.domain.repository.CommunicationMessageRepository;
import com.davidsonaguiar.orderservice.domain.repository.OutboxEventRepository;
import com.davidsonaguiar.orderservice.validation.ChannelValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommunicationOrderService {

    public static final String BASE_PATH = "/tmf-api/communicationManagement/v4/communicationMessage";

    private final CommunicationMessageRepository messageRepository;
    private final OutboxEventRepository outboxRepository;
    private final ChannelValidator channelValidator;

    @Transactional
    public CommunicationMessageResponse createMessage(CommunicationMessageRequest request, String idempotencyKey) {
        channelValidator.validate(request);

        if (StringUtils.hasText(idempotencyKey)) {
            var existing = messageRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return toResponse(existing.get());
            }
        }

        UUID messageId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        CommunicationMessageEntity messageEntity = CommunicationMessageEntity.builder()
                .id(messageId)
                .href(BASE_PATH + "/" + messageId)
                .idempotencyKey(StringUtils.hasText(idempotencyKey) ? idempotencyKey : null)
                .state(CommunicationState.INITIAL)
                .description(request.description())
                .messageType(request.messageType())
                .priority(request.priority())
                .subject(request.subject())
                .content(request.content())
                .scheduledSendTime(request.scheduledSendTime())
                .sender(request.sender())
                .receivers(request.receiver())
                .characteristics(request.characteristic())
                .atType(request.atType() != null ? request.atType() : "CommunicationMessage")
                .createdAt(now)
                .updatedAt(now)
                .build();

        messageRepository.save(messageEntity);

        UUID eventId = UUID.randomUUID();
        CommunicationDispatchEvent dispatchEvent = new CommunicationDispatchEvent(
                eventId,
                messageId,
                request.messageType(),
                request.subject(),
                request.content(),
                request.sender(),
                request.receiver(),
                request.characteristic(),
                now
        );

        OutboxEventEntity outboxEntity = OutboxEventEntity.builder()
                .id(eventId)
                .aggregateType("CommunicationMessage")
                .aggregateId(messageId)
                .eventType("CommunicationMessageCreateEvent")
                .payload(dispatchEvent)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .createdAt(now)
                .build();

        outboxRepository.save(outboxEntity);

        return toResponse(messageEntity);
    }

    @Transactional(readOnly = true)
    public CommunicationMessageResponse getById(UUID id) {
        return messageRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CommunicationMessage não encontrado para o id: " + id
                ));
    }

    @Transactional(readOnly = true)
    public List<CommunicationMessageResponse> listMessages(CommunicationState state, int offset, int limit) {
        int safeLimit = Math.clamp(limit, 1, 100);
        int page = Math.max(offset, 0) / safeLimit;
        PageRequest pageable = PageRequest.of(page, safeLimit);

        List<CommunicationMessageEntity> entities = (state != null)
                ? messageRepository.findByStateOrderByCreatedAtDesc(state, pageable)
                : messageRepository.findAllByOrderByCreatedAtDesc(pageable);

        return entities.stream()
                .map(this::toResponse)
                .toList();
    }

    private CommunicationMessageResponse toResponse(CommunicationMessageEntity entity) {
        return new CommunicationMessageResponse(
                entity.getId(),
                entity.getHref(),
                entity.getState(),
                entity.getDescription(),
                entity.getMessageType(),
                entity.getPriority(),
                entity.getSubject(),
                entity.getContent(),
                entity.getScheduledSendTime(),
                entity.getSendTime(),
                entity.getSender(),
                entity.getReceivers(),
                entity.getCharacteristics(),
                entity.getAtType()
        );
    }
}