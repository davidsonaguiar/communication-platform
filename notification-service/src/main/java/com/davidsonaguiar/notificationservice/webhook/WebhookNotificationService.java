package com.davidsonaguiar.notificationservice.webhook;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import com.davidsonaguiar.common.tmf681.event.Tmf681StateChangeEvent;
import com.davidsonaguiar.notificationservice.domain.entity.EventSubscriptionEntity;
import com.davidsonaguiar.notificationservice.domain.repository.EventSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookNotificationService {

    public static final String EVENT_CREATE = "CommunicationMessageCreateEvent";
    public static final String EVENT_STATE_CHANGE = "CommunicationMessageStateChangeEvent";
    public static final String EVENT_DELETE = "CommunicationMessageDeleteEvent";

    private final EventSubscriptionRepository subscriptionRepository;
    private final RestClient restClient = RestClient.create();

    public void notifyStateChange(CommunicationMessageResponse messageResponse) {
        notifyEvent(EVENT_STATE_CHANGE, messageResponse);
    }

    public void notifyEvent(String eventType, CommunicationMessageResponse messageResponse) {
        List<EventSubscriptionEntity> subscriptions = subscriptionRepository.findByActiveTrue();
        if (subscriptions.isEmpty()) {
            return;
        }

        Tmf681StateChangeEvent payload = new Tmf681StateChangeEvent(
                UUID.randomUUID(),
                OffsetDateTime.now(ZoneOffset.UTC),
                eventType,
                new Tmf681StateChangeEvent.EventPayload(messageResponse)
        );

        for (EventSubscriptionEntity sub : subscriptions) {
            if (!matchesQuery(sub.getQuery(), eventType, messageResponse)) {
                continue;
            }
            sendCallback(sub, payload);
        }
    }

    private boolean matchesQuery(String query, String eventType, CommunicationMessageResponse msg) {
        if (!StringUtils.hasText(query)) {
            return true;
        }

        for (String param : query.split("&")) {
            String trimmed = param.trim();

            if (trimmed.startsWith("state=")) {
                String expectedState = trimmed.substring("state=".length()).trim();
                if (msg.state() == null) {
                    return false;
                }
                boolean matchesState = msg.state().getValue().equalsIgnoreCase(expectedState)
                        || msg.state().name().equalsIgnoreCase(expectedState);
                if (!matchesState) {
                    return false;
                }
            } else if (trimmed.startsWith("eventType=")) {
                String expectedEventType = trimmed.substring("eventType=".length()).trim();
                if (!eventType.equalsIgnoreCase(expectedEventType)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void sendCallback(EventSubscriptionEntity sub, Tmf681StateChangeEvent payload) {
        try {
            restClient.post()
                    .uri(sub.getCallback())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            log.info("[WEBHOOK-HUB] Callback enviado com sucesso | subscriptionId={} | eventType={} | url={} | state={}",
                    sub.getId(), payload.eventType(), sub.getCallback(), payload.event().communicationMessage().state());

        } catch (Exception ex) {
            log.warn("[WEBHOOK-HUB] Falha ao entregar callback para {} (subscriptionId={}): {}",
                    sub.getCallback(), sub.getId(), ex.getMessage());
        }
    }
}