package com.davidsonaguiar.orderservice.domain.enums;

public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED,
    CANCELLED,
}