package com.familyvault.vault.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateVaultGroupRequest(
        @NotNull UUID familyId,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @Size(max = 20) String color,
        @Size(max = 40) String icon,
        Boolean restricted
) {
}
