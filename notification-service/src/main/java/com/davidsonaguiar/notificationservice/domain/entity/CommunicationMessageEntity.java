package com.davidsonaguiar.notificationservice.domain.entity;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "communication_message")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CommunicationMessageEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CommunicationState state;

    @Column(name = "send_time")
    private OffsetDateTime sendTime;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}