package com.davidsonaguiar.outboxrelayservice.worker;

import com.davidsonaguiar.common.tmf681.event.CommunicationDispatchEvent;
import com.davidsonaguiar.outboxrelayservice.domain.entity.OutboxEventEntity;
import com.davidsonaguiar.outboxrelayservice.domain.enums.OutboxStatus;
import com.davidsonaguiar.outboxrelayservice.domain.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPollingRelay {

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, CommunicationDispatchEvent> kafkaTemplate;

    @Value("${app.outbox.topic}")
    private String topicName;

    @Value("${app.outbox.batch-size:50}")
    private int batchSize;

    @Value("${app.outbox.max-retries:5}")
    private int maxRetries;

    @Scheduled(fixedDelayString = "${app.outbox.polling-delay-ms:1000}")
    @Transactional
    public void relayPendingEvents() {
        List<OutboxEventEntity> pendingEvents = outboxRepository.findPendingEventsForUpdate(batchSize);

        if (pendingEvents.isEmpty()) {
            return;
        }

        log.debug("Processando lote de {} eventos pendentes do Outbox", pendingEvents.size());

        for (OutboxEventEntity event : pendingEvents) {
            publishSingleEvent(event);
        }
    }

    private void publishSingleEvent(OutboxEventEntity event) {
        try {
            String partitionKey = event.getAggregateId().toString();

            kafkaTemplate.send(topicName, partitionKey, event.getPayload())
                    .get(5, TimeUnit.SECONDS);

            event.setStatus(OutboxStatus.PUBLISHED);
            event.setPublishedAt(OffsetDateTime.now(ZoneOffset.UTC));

            log.info("Evento Outbox {} (communicationMessageId={}) publicado no tópico {}",
                    event.getId(), event.getAggregateId(), topicName);

        } catch (Exception ex) {
            int nextRetry = event.getRetryCount() + 1;
            event.setRetryCount(nextRetry);

            if (nextRetry >= maxRetries) {
                event.setStatus(OutboxStatus.FAILED);
                log.error("Evento Outbox {} excedeu {} tentativas e foi marcado como FAILED",
                        event.getId(), maxRetries, ex);
            } else {
                log.warn("Falha ao publicar evento Outbox {} (tentativa {}/{}). Será reprocessado no próximo ciclo.",
                        event.getId(), nextRetry, maxRetries, ex);
            }
        }
    }
}