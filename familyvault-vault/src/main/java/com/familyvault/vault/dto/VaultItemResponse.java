package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

public record VaultItemResponse(
        UUID id,
        UUID familyId,
        UUID createdBy,
        String title,
        String category,
        String username,
        String secret,
        String notes,
        String url,
        boolean canEdit,
        boolean canShare,
        boolean canDelete,
        Instant createdAt,
        Instant updatedAt
) {
}
