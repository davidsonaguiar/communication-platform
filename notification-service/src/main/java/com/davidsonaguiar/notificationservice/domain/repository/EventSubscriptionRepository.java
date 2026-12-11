package com.davidsonaguiar.notificationservice.domain.repository;

import com.davidsonaguiar.notificationservice.domain.entity.EventSubscriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface EventSubscriptionRepository extends JpaRepository<EventSubscriptionEntity, UUID> {
    List<EventSubscriptionEntity> findByActiveTrue();
}