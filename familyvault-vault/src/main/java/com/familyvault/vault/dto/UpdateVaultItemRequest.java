package com.familyvault.vault.dto;

import com.familyvault.vault.domain.VaultCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateVaultItemRequest(
        @NotBlank @Size(max = 200) String title,
        @NotNull VaultCategory category,
        @Size(max = 255) String username,
        @NotBlank @Size(max = 2000) String secret,
        @Size(max = 4000) String notes,
        @Size(max = 500) String url
) {
}
