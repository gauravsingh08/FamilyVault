package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

public record VaultItemSummaryResponse(
        UUID id,
        UUID familyId,
        UUID createdBy,
        String title,
        String category,
        String username,
        String url,
        boolean canEdit,
        boolean canShare,
        boolean canDelete,
        boolean favorite,
        Instant expiresAt,
        Integer remindBeforeDays,
        Instant updatedAt
) {
}
