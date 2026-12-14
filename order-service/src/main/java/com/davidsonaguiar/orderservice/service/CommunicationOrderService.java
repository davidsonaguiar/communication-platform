package com.davidsonaguiar.orderservice.service;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessagePatchRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageRequest;
import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.orderservice.api.exception.ResourceNotFoundException;
import com.davidsonaguiar.orderservice.domain.entity.CommunicationMessageEntity;
import com.davidsonaguiar.orderservice.domain.entity.OutboxEventEntity;
import com.davidsonaguiar.orderservice.domain.enums.OutboxStatus;
import com.davidsonaguiar.orderservice.domain.repository.CommunicationMessageRepository;
import com.davidsonaguiar.orderservice.domain.repository.OffsetBasedPageRequest;
import com.davidsonaguiar.orderservice.domain.repository.OutboxEventRepository;
import com.davidsonaguiar.orderservice.validation.ChannelValidator;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
        OffsetDateTime effectiveSendTime = (request.scheduledSendTime() != null && request.scheduledSendTime().isAfter(now))
                ? request.scheduledSendTime()
                : now;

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
                request.attachment(),
                now
        );

        OutboxEventEntity outboxEntity = OutboxEventEntity.builder()
                .id(eventId)
                .aggregateType("CommunicationMessage")
                .aggregateId(messageId)
                .eventType("CommunicationMessageCreateEvent")
                .payload(dispatchEvent)
                .status(OutboxStatus.PENDING)
                .availableAt(effectiveSendTime)
                .retryCount(0)
                .createdAt(now)
                .build();

        outboxRepository.save(outboxEntity);

        return toResponse(messageEntity);
    }

    @Transactional
    public CommunicationMessageResponse patchMessage(UUID id, CommunicationMessagePatchRequest patch) {
        CommunicationMessageEntity entity = messageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "CommunicationMessage não encontrado para o id: " + id
                ));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        if (patch.state() == CommunicationState.CANCELLED) {
            if (entity.getState() != CommunicationState.INITIAL) {
                throw new IllegalStateException(
                        "Não é possível cancelar uma mensagem no estado atual: " + entity.getState().getValue()
                );
            }

            int updatedOutbox = outboxRepository.cancelPendingByAggregateId(id, OutboxStatus.CANCELLED);
            if (updatedOutbox == 0) {
                throw new IllegalStateException("O evento já foi capturado para envio e não pode mais ser cancelado.");
            }

            entity.setState(CommunicationState.CANCELLED);
            entity.setUpdatedAt(now);
            messageRepository.save(entity);

            UUID cancelEventId = UUID.randomUUID();
            CommunicationDispatchEvent cancelEvent = new CommunicationDispatchEvent(
                    cancelEventId,
                    entity.getId(),
                    entity.getMessageType(),
                    entity.getSubject(),
                    entity.getContent(),
                    entity.getSender(),
                    entity.getReceivers(),
                    entity.getCharacteristics(),
                    entity.getAttachments(),
                    now
            );

            outboxRepository.save(OutboxEventEntity.builder()
                    .id(cancelEventId)
                    .aggregateType("CommunicationMessage")
                    .aggregateId(entity.getId())
                    .eventType("CommunicationMessageStateChangeEvent")
                    .payload(cancelEvent)
                    .status(OutboxStatus.PENDING)
                    .availableAt(now)
                    .retryCount(0)
                    .createdAt(now)
                    .build());

            return toResponse(entity);
        }

        if (patch.scheduledSendTime() != null) {
            if (entity.getState() != CommunicationState.INITIAL) {
                throw new IllegalStateException("Só é possível reagendar mensagens no estado 'initial'.");
            }
            OffsetDateTime newAvailableAt = patch.scheduledSendTime().isAfter(now) ? patch.scheduledSendTime() : now;
            int rescheduled = outboxRepository.reschedulePendingByAggregateId(id, newAvailableAt);
            if (rescheduled == 0) {
                throw new IllegalStateException("O evento já foi capturado para envio e não pode mais ser reagendado.");
            }
            entity.setScheduledSendTime(patch.scheduledSendTime());
            entity.setUpdatedAt(now);
        }

        if (StringUtils.hasText(patch.description())) {
            entity.setDescription(patch.description());
            entity.setUpdatedAt(now);
        }

        return toResponse(messageRepository.save(entity));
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
    public Page<CommunicationMessageResponse> searchMessages(
            CommunicationState state,
            MessageType messageType,
            String priority,
            int offset,
            int limit) {

        int safeLimit = Math.clamp(limit, 1, 100);
        long safeOffset = Math.max(offset, 0);
        Pageable pageable = new OffsetBasedPageRequest(safeOffset, safeLimit, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<CommunicationMessageEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (state != null) {
                predicates.add(cb.equal(root.get("state"), state));
            }
            if (messageType != null) {
                predicates.add(cb.equal(root.get("messageType"), messageType));
            }
            if (StringUtils.hasText(priority)) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return messageRepository.findAll(spec, pageable)
                .map(this::toResponse);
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
                entity.getAttachments(),
                entity.getAtType()
        );
    }
}