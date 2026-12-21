package com.opslens.api.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

public record CreateApplicationRequest(
    @NotBlank(message = "name is required")
    @Size(max = 100, message = "name must be at most 100 characters")
    String name,

    @NotBlank(message = "healthUrl is required")
    @URL(message = "healthUrl must be a valid URL")
    @Size(max = 500)
    String healthUrl,

    @Size(max = 500)
    String description
) {}