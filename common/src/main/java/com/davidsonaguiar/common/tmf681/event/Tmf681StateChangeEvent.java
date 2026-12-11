package com.davidsonaguiar.common.tmf681.event;

import com.davidsonaguiar.common.tmf681.dto.CommunicationMessageResponse;
import java.time.OffsetDateTime;
import java.util.UUID;

public record Tmf681StateChangeEvent(
        UUID eventId,
        OffsetDateTime eventTime,
        String eventType,
        EventPayload event
) {
    public record EventPayload(
            CommunicationMessageResponse communicationMessage
    ) {}
}