package com.familyvault.vault.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCategoryRequest(
        @NotNull UUID familyId,
        @NotBlank @Size(max = 80) String label
) {
}
