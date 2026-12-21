package com.opslens.api.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

public record UpdateApplicationRequest(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @URL @Size(max = 500) String healthUrl,
    @Size(max = 500) String description
) {}