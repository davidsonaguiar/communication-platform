package com.davidsonaguiar.common.tmf681.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Characteristic(
        @NotBlank(message = "Nome da characteristic é obrigatório") String name,
        @NotBlank(message = "Valor da characteristic é obrigatório") String value
) {}