package com.davidsonaguiar.notificationservice.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.UUID;

@Entity
@Table(name = "event_subscription")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class EventSubscriptionEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String callback;

    private String query;

    @Column(nullable = false)
    private boolean active;
}