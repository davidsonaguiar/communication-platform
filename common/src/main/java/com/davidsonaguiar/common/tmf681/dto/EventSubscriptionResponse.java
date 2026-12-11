package com.davidsonaguiar.common.tmf681.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventSubscriptionResponse(
        UUID id,
        String callback,
        String query
) {}