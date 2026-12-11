package com.davidsonaguiar.common.tmf681.dto;

import jakarta.validation.constraints.NotBlank;

public record EventSubscriptionRequest(
        @NotBlank(message = "O campo 'callback' (URL) é obrigatório")
        String callback,
        String query
) {}