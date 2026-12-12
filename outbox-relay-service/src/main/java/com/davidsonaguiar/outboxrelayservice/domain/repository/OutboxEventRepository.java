package com.davidsonaguiar.outboxrelayservice.domain.repository;

import com.davidsonaguiar.outboxrelayservice.domain.entity.OutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {

    @Query(value = """
        SELECT * FROM outbox_events
         WHERE status = 'PENDING'
           AND available_at <= NOW()
         ORDER BY available_at ASC, created_at ASC
         LIMIT :batchSize
         FOR UPDATE SKIP LOCKED
        """, nativeQuery = true)
    List<OutboxEventEntity> findPendingEventsForUpdate(@Param("batchSize") int batchSize);
}