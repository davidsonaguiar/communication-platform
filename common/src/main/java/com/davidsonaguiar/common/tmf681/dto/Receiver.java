package com.davidsonaguiar.common.tmf681.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Receiver(
        String id,
        String name,
        @Email(message = "E-mail do destinatário inválido") String email,
        String phoneNumber
) {}