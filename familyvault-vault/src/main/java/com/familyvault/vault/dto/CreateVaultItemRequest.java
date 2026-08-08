package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CreateVaultItemRequest(
        @NotNull UUID familyId,
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 50) String category,
        @Size(max = 255) String username,
        @NotBlank @Size(max = 2000) String secret,
        @Size(max = 4000) String notes,
        @Size(max = 500) String url,
        Instant expiresAt,
        @PositiveOrZero Integer remindBeforeDays
) {
}
