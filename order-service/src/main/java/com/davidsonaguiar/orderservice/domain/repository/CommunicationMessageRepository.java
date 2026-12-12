package com.davidsonaguiar.orderservice.domain.repository;

import com.davidsonaguiar.orderservice.domain.entity.CommunicationMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface CommunicationMessageRepository extends
        JpaRepository<CommunicationMessageEntity, UUID>,
        JpaSpecificationExecutor<CommunicationMessageEntity> {

    Optional<CommunicationMessageEntity> findByIdempotencyKey(String idempotencyKey);
}