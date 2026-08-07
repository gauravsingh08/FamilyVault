package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

public record PasswordHistoryResponse(
        UUID id,
        UUID credentialId,
        UUID changedBy,
        Instant changedAt
) {
}
