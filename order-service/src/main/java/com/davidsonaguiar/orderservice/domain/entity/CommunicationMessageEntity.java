package com.davidsonaguiar.orderservice.domain.entity;

import com.davidsonaguiar.common.tmf681.dto.AttachmentRefOrValue;
import com.davidsonaguiar.common.tmf681.dto.Characteristic;
import com.davidsonaguiar.common.tmf681.dto.Receiver;
import com.davidsonaguiar.common.tmf681.dto.Sender;
import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.common.tmf681.enums.MessageType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "communication_message")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommunicationMessageEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String href;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private CommunicationState state;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "message_type", nullable = false, length = 20)
    private MessageType messageType;

    @Column(length = 20)
    private String priority;

    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "scheduled_send_time")
    private OffsetDateTime scheduledSendTime;

    @Column(name = "send_time")
    private OffsetDateTime sendTime;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sender_json", columnDefinition = "jsonb")
    private Sender sender;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "receivers_json", nullable = false, columnDefinition = "jsonb")
    private List<Receiver> receivers;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "characteristics_json", columnDefinition = "jsonb")
    private List<Characteristic> characteristics;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attachments", columnDefinition = "jsonb")
    private List<AttachmentRefOrValue> attachments;

    @Column(name = "at_type", length = 100)
    private String atType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "failed_at")
    private OffsetDateTime failedAt;

    @Column(name = "retry_count", nullable = false)
    private int retryCount = 0;

    public void prepareForRetry() {
        this.state = CommunicationState.INITIAL;
        this.failureReason = null;
        this.failedAt = null;
        this.retryCount++;
        this.updatedAt = OffsetDateTime.now(ZoneOffset.UTC);
    }
}
