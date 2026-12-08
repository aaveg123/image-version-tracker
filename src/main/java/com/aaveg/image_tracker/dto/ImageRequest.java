package com.aaveg.image_tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ImageRequest(
        @NotBlank(message = "imageName is required")
        @jakarta.validation.constraints.Size(max = 500)
        String imageName,

        @Pattern(regexp = "(?i)postgresql", message = "Only postgresql storage is supported")
        String storage
) {}
