package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.vault.domain.SharePermission;

public record VaultGroupMemberResponse(
        UUID groupId,
        UUID userId,
        SharePermission permission,
        UUID assignedBy,
        Instant assignedAt
) {
}
