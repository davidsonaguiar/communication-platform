package com.davidsonaguiar.orderservice.domain.repository;

import com.davidsonaguiar.orderservice.domain.entity.OutboxEventEntity;
import com.davidsonaguiar.orderservice.domain.enums.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {

    @Modifying
    @Query("""
        UPDATE OutboxEventEntity o
           SET o.status = :newStatus
         WHERE o.aggregateId = :aggregateId
           AND o.status = 'PENDING'
        """)
    int cancelPendingByAggregateId(
            @Param("aggregateId") UUID aggregateId,
            @Param("newStatus") OutboxStatus newStatus);

    @Modifying
    @Query("""
        UPDATE OutboxEventEntity o
           SET o.availableAt = :newAvailableAt
         WHERE o.aggregateId = :aggregateId
           AND o.status = 'PENDING'
        """)
    int reschedulePendingByAggregateId(
            @Param("aggregateId") UUID aggregateId,
            @Param("newAvailableAt") OffsetDateTime newAvailableAt);
}