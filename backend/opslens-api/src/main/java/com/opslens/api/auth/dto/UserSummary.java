package com.opslens.api.auth.dto;

import java.util.Set;

public record UserSummary(
    Long id,
    String email,
    String fullName,
    Set<String> roles
) {}