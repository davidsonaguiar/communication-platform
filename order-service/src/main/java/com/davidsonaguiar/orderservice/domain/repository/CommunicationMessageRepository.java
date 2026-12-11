package com.davidsonaguiar.orderservice.domain.repository;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import com.davidsonaguiar.orderservice.domain.entity.CommunicationMessageEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommunicationMessageRepository extends JpaRepository<CommunicationMessageEntity, UUID> {
    Optional<CommunicationMessageEntity> findByIdempotencyKey(String idempotencyKey);
    List<CommunicationMessageEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<CommunicationMessageEntity> findByStateOrderByCreatedAtDesc(CommunicationState state, Pageable pageable);
}