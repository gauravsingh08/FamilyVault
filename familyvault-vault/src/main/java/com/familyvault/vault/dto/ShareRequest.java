package com.familyvault.vault.dto;

import java.util.UUID;

import com.familyvault.vault.domain.SharePermission;

import jakarta.validation.constraints.NotNull;

public record ShareRequest(
        @NotNull UUID userId,
        @NotNull SharePermission permission
) {
}
