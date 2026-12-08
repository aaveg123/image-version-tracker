package com.aaveg.image_tracker.deployment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;

public record DeploymentRequest(
        @NotBlank(message = "deploymentId is required")
        @jakarta.validation.constraints.Size(max = 255)
        String deploymentId,

        @NotBlank(message = "serviceName is required")
        @jakarta.validation.constraints.Size(max = 255)
        String serviceName,

        @NotBlank(message = "environment is required")
        @jakarta.validation.constraints.Size(max = 255)
        String environment,

        @NotNull(message = "imageVersionId is required")
        @Positive(message = "imageVersionId must be positive")
        Long imageVersionId,

        @NotBlank(message = "status is required")
        @Pattern(regexp = "(?i)SUCCESS|FAILED|ROLLED_BACK",
                 message = "status must be SUCCESS, FAILED, or ROLLED_BACK")
        String status
) {}
