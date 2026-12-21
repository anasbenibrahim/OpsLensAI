package com.opslens.api.application.dto;

import java.time.Instant;

public record ApplicationResponse(
    Long id,
    String name,
    String healthUrl,
    String description,
    boolean active,
    OwnerSummary owner,
    Instant createdAt,
    Instant updatedAt
) {
    public record OwnerSummary(Long id, String email, String fullName) {}
}