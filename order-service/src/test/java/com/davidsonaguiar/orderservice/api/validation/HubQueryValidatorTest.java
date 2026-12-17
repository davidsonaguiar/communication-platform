package com.davidsonaguiar.orderservice.api.validation;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HubQueryValidatorTest {

    @Test
    void shouldAcceptEmptyQuery() {
        for (String query : new String[]{null, "", "   "}) {
            assertThatCode(() -> HubQueryValidator.validate(query))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void shouldAcceptSupportedStates() {
        for (String state : List.of(
                "initial", "inProgress", "completed", "failed", "cancelled",
                "INITIAL", "IN_PROGRESS", "COMPLETED", "FAILED", "CANCELLED")) {
            assertThatCode(() -> HubQueryValidator.validate("state=" + state))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void shouldAcceptSupportedEventTypesCaseInsensitively() {
        for (String eventType : List.of(
                "CommunicationMessageCreateEvent",
                "CommunicationMessageStateChangeEvent",
                "CommunicationMessageDeleteEvent",
                "communicationmessagedeleteevent")) {
            assertThatCode(() -> HubQueryValidator.validate("eventType=" + eventType))
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void shouldAcceptCombinedFilters() {
        assertThatCode(() -> HubQueryValidator.validate(
                "state=completed&eventType=CommunicationMessageDeleteEvent"))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectMalformedAndUnsupportedFilters() {
        assertThatThrownBy(() -> HubQueryValidator.validate("state"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("chave=valor");

        assertThatThrownBy(() -> HubQueryValidator.validate("unsupported=value"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Chave de filtro não suportada");
    }

    @Test
    void shouldRejectUnsupportedStateAndEventTypeValues() {
        assertThatThrownBy(() -> HubQueryValidator.validate("state=queued"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Valor inválido para state");

        assertThatThrownBy(() -> HubQueryValidator.validate("eventType=UnknownEvent"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Valor inválido para eventType");

        assertThatThrownBy(() -> HubQueryValidator.validate("state="))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Valor inválido para state");
    }
}
