package com.davidsonaguiar.orderservice.api.validation;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public final class HubQueryValidator {

    private static final Set<String> VALID_EVENT_TYPES = Set.of(
            "CommunicationMessageCreateEvent",
            "CommunicationMessageStateChangeEvent",
            "CommunicationMessageDeleteEvent"
    );

    private static final Set<String> VALID_STATES = Arrays.stream(CommunicationState.values())
            .flatMap(s -> java.util.stream.Stream.of(s.getValue().toLowerCase(), s.name().toLowerCase()))
            .collect(Collectors.toSet());

    private HubQueryValidator() {
    }

    public static void validate(String query) {
        if (!StringUtils.hasText(query)) {
            return;
        }

        for (String param : query.split("&")) {
            String trimmed = param.trim();
            if (trimmed.isEmpty()) {
                continue;
            }

            if (!trimmed.contains("=")) {
                throw new IllegalArgumentException(
                        "Parâmetro de query inválido: '" + trimmed + "'. Use o formato chave=valor (ex.: state=completed).");
            }

            String[] parts = trimmed.split("=", 2);
            String key = parts[0].trim();
            String value = parts[1].trim();

            switch (key) {
                case "eventType" -> {
                    boolean valid = VALID_EVENT_TYPES.stream()
                            .anyMatch(e -> e.equalsIgnoreCase(value));
                    if (!valid) {
                        throw new IllegalArgumentException(
                                "Valor inválido para eventType: '" + value + "'. Valores aceitos: " + VALID_EVENT_TYPES);
                    }
                }
                case "state" -> {
                    if (!VALID_STATES.contains(value.toLowerCase())) {
                        throw new IllegalArgumentException(
                                "Valor inválido para state: '" + value
                                        + "'. Valores aceitos: initial, inProgress, completed, failed, cancelled.");
                    }
                }
                default -> throw new IllegalArgumentException(
                        "Chave de filtro não suportada na query: '" + key + "'. Use 'eventType' ou 'state'.");
            }
        }
    }
}