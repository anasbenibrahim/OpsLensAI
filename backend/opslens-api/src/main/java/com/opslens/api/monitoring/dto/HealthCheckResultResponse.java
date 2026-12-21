package com.opslens.api.monitoring.dto;

import com.opslens.api.monitoring.entity.HealthStatus;

import java.time.Instant;

public record HealthCheckResultResponse(
    Long id,
    HealthStatus status,
    Integer httpStatus,
    Long responseTimeMs,
    String errorMessage,
    Instant checkedAt
) {}