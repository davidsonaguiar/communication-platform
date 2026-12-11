package com.davidsonaguiar.orderservice.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "event_subscription")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EventSubscriptionEntity {

    @Id
    private UUID id;

    @Column(nullable = false, length = 512)
    private String callback;

    @Column(length = 255)
    private String query;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}