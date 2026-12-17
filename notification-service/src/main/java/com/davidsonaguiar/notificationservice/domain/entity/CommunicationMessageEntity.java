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

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "failed_at")
    private OffsetDateTime failedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount = 0;
}