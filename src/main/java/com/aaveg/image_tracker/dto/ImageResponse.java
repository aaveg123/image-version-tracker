package com.aaveg.image_tracker.dto;

import java.time.Instant;

public record ImageResponse(
        Long id,
        String imageName,
        String tag,
        String version,
        String imageId,
        String repoDigest,
        String versionType,
        String commitHash,
        Instant imageCreatedAt,
        Instant timestamp
) {}
