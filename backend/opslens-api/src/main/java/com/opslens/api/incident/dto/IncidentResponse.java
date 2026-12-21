package com.opslens.api.incident.dto;

import com.opslens.api.incident.entity.IncidentSeverity;
import com.opslens.api.incident.entity.IncidentStatus;
import com.opslens.api.incident.entity.IncidentType;

import java.time.Instant;

public record IncidentResponse(
    Long id,
    Long applicationId,
    String applicationName,
    IncidentType type,
    IncidentSeverity severity,
    IncidentStatus status,
    String message,
    Instant detectedAt,
    Instant acknowledgedAt,
    Instant resolvedAt
) {}