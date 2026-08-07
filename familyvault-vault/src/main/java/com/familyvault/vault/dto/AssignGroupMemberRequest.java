package com.familyvault.vault.dto;

import java.util.UUID;

import com.familyvault.vault.domain.SharePermission;

import jakarta.validation.constraints.NotNull;

public record AssignGroupMemberRequest(
        @NotNull UUID userId,
        @NotNull SharePermission permission
) {
}
