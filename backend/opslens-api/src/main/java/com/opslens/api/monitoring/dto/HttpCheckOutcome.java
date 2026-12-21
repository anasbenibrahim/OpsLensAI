package com.opslens.api.monitoring.dto;

import com.opslens.api.monitoring.entity.HealthStatus;

public record HttpCheckOutcome(
    HealthStatus status,
    Integer httpStatus,
    long responseTimeMs,
    String errorMessage
) {}