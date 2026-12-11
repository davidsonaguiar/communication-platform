package com.davidsonaguiar.common.tmf681.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Sender(
        String id,
        String name,
        @Email(message = "E-mail do remetente inválido") String email,
        String phoneNumber
) {}