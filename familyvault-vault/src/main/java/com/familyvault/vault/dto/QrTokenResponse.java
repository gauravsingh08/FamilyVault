package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.vault.domain.QrType;

public record QrTokenResponse(
        UUID id,
        UUID vaultItemId,
        QrType qrType,
        String token,
        String payload,
        Instant expiresAt,
        Integer maxUses,
        int useCount,
        boolean revoked,
        Instant createdAt
) {
}
