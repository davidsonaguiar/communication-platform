package com.davidsonaguiar.common.tmf681.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AttachmentRefOrValue(
        String id,
        String href,
        String name,
        String description,
        String attachmentType,
        String mimeType,
        String content,
        String url,
        @JsonProperty("@type")
        String atType
) {}