package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        UUID familyId,
        String code,
        String label,
        String icon,
        boolean system,
        Instant createdAt
) {
}
