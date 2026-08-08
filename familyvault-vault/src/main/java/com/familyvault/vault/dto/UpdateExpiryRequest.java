package com.familyvault.vault.dto;

import java.time.Instant;

import jakarta.validation.constraints.PositiveOrZero;

public record UpdateExpiryRequest(
        Instant expiresAt,
        @PositiveOrZero Integer remindBeforeDays
) {
}
