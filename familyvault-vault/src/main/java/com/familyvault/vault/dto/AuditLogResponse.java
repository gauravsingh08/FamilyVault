package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.vault.domain.AuditAction;

public record AuditLogResponse(
        UUID id,
        UUID familyId,
        UUID vaultItemId,
        UUID actorUserId,
        AuditAction action,
        String details,
        Instant createdAt
) {
}
