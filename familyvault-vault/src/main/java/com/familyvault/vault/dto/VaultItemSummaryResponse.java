package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.vault.domain.VaultCategory;

public record VaultItemSummaryResponse(
        UUID id,
        UUID familyId,
        UUID createdBy,
        String title,
        VaultCategory category,
        String username,
        String url,
        boolean canEdit,
        boolean canShare,
        boolean canDelete,
        Instant updatedAt
) {
}
