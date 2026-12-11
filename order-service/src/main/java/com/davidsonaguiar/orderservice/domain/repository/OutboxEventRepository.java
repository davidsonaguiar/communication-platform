package com.davidsonaguiar.orderservice.domain.repository;

import com.davidsonaguiar.orderservice.domain.entity.OutboxEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, UUID> {
}
