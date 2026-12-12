package com.davidsonaguiar.common.tmf681.dto;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import java.time.OffsetDateTime;

public record CommunicationMessagePatchRequest(
        CommunicationState state,
        OffsetDateTime scheduledSendTime,
        String description
) {}