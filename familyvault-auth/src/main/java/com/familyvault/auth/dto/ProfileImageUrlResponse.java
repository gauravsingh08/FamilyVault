package com.familyvault.auth.dto;

import java.time.Instant;

public record ProfileImageUrlResponse(
        String url,
        Instant expiresAt
) {
}
