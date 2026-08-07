package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.vault.domain.SharePermission;

public record ShareResponse(
        UUID id,
        UUID vaultItemId,
        UUID sharedWithUserId,
        SharePermission permission,
        UUID sharedBy,
        Instant createdAt
) {
}
