package com.familyvault.auth.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.auth.domain.RoleName;

public record FamilyResponse(
        UUID id,
        String name,
        RoleName role,
        Instant createdAt
) {
}
