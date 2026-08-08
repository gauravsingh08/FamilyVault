package com.familyvault.vault.dto;

import com.familyvault.vault.domain.QrType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateQrRequest(
        @NotNull QrType qrType,
        @Min(1) @Max(365) Integer expiresInDays,
        @Min(1) Integer maxUses
) {
}
