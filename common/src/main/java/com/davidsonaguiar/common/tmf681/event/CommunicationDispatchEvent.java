package com.davidsonaguiar.common.tmf681.event;

import com.davidsonaguiar.common.tmf681.dto.AttachmentRefOrValue;
import com.davidsonaguiar.common.tmf681.dto.Characteristic;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.dto.Sender;
import com.davidsonaguiar.common.tmf681.enums.MessageType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record CommunicationDispatchEvent(
        UUID eventId,
        String eventType,
        UUID communicationMessageId,
        MessageType messageType,
        String subject,
        String content,
        Sender sender,
        List<Receiver> receivers,
        List<Characteristic> characteristics,
        List<AttachmentRefOrValue> attachments,
        OffsetDateTime createdAt
) {}