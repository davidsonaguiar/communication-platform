package com.davidsonaguiar.notificationservice.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Entity
@Table(name = "event_subscription")
@Getter
@Setter
@NoArgsConstructor
public class EventSubscriptionEntity {

    @Id
    private UUID id;

    private String callback;

    private String query;

    private boolean active = true;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures = 0;

    @Column(name = "last_failure_at")
    private OffsetDateTime lastFailureAt;

    @Column(name = "disabled_reason")
    private String disabledReason;

    public void recordSuccess() {
        if (this.consecutiveFailures > 0 || this.lastFailureAt != null) {
            this.consecutiveFailures = 0;
            this.lastFailureAt = null;
            this.disabledReason = null;
        }
    }

    public boolean recordFailure(int maxConsecutiveFailures, String errorMessage) {
        this.consecutiveFailures++;
        this.lastFailureAt = OffsetDateTime.now(ZoneOffset.UTC);

        if (this.consecutiveFailures >= maxConsecutiveFailures) {
            this.active = false;
            this.disabledReason = "Desativado automaticamente após " + this.consecutiveFailures
                    + " falhas consecutivas. Último erro: " + truncate(errorMessage, 180);
            return true; // indica que acabou de ser desativado
        }
        return false;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "sem detalhes";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}