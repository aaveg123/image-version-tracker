package com.aaveg.image_tracker.deployment.dto;

import java.time.Instant;

public record DeploymentResponse(
        Long id,
        String deploymentId,
        String serviceName,
        String environment,
        Long imageVersionId,
        String imageName,
        String imageDigest,
        String commitHash,
        String status,
        Instant deployedAt
) {}
