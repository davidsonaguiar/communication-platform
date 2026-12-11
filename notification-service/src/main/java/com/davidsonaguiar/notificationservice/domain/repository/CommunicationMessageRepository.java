package com.davidsonaguiar.notificationservice.domain.repository;

import com.davidsonaguiar.notificationservice.domain.entity.CommunicationMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CommunicationMessageRepository extends JpaRepository<CommunicationMessageEntity, UUID> {
}