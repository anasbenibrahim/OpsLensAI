package com.opslens.api.monitoring.dto;

import com.opslens.api.monitoring.entity.HealthStatus;

import java.time.Instant;

public record ApplicationHealthResponse(
    Long applicationId,
    String applicationName,
    HealthStatus currentStatus,
    Instant lastCheckAt,
    Long lastResponseTimeMs,
    int consecutiveFailures,
    double uptime24h,
    long totalChecks24h,
    long upChecks24h
) {}