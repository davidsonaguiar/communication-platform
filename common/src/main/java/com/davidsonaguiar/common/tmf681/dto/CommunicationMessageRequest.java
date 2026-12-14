package com.davidsonaguiar.common.tmf681.dto;

import com.davidsonaguiar.common.tmf681.enums.MessageType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommunicationMessageRequest(
        String description,

        @NotNull(message = "O campo messageType (email ou sms) é obrigatório")
        MessageType messageType,

        String priority,
        String subject,

        @NotBlank(message = "O conteúdo (content) da mensagem é obrigatório")
        String content,

        OffsetDateTime scheduledSendTime,

        @Valid
        Sender sender,

        @NotEmpty(message = "Pelo menos um destinatário (receiver) deve ser informado")
        List<@Valid Receiver> receiver,

        @Valid
        List<@Valid Characteristic> characteristic,

        @Valid
        List<@Valid AttachmentRefOrValue> attachment,

        @JsonProperty("@type")
        String atType,

        @JsonProperty("@baseType")
        String atBaseType
) {}