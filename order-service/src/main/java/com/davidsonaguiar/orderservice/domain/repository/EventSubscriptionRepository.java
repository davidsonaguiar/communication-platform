package com.davidsonaguiar.orderservice.domain.repository;

import com.davidsonaguiar.orderservice.domain.entity.EventSubscriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface EventSubscriptionRepository extends JpaRepository<EventSubscriptionEntity, UUID> {
}