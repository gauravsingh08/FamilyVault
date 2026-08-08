package com.familyvault.auth.dto;

import java.time.Instant;

public record ProfileImageResponse(
        String objectKey,
        String originalFileName,
        String contentType,
        long fileSize,
        Instant uploadedAt,
        boolean replaced
) {
}
