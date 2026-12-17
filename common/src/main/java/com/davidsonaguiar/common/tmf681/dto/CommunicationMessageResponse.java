package com.davidsonaguiar.common.tmf681.dto;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommunicationMessageResponse(
        UUID id,
        String href,
        CommunicationState state,
        String description,
        MessageType messageType,
        String priority,
        String subject,
        String content,
        OffsetDateTime scheduledSendTime,
        OffsetDateTime sendTime,
        Sender sender,
        List<Receiver> receiver,
        List<Characteristic> characteristic,
        List<AttachmentRefOrValue> attachment,
        String failureReason,
        OffsetDateTime failedAt,
        Integer retryCount,
        @JsonProperty("@type")
        String atType
) {}