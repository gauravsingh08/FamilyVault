package com.familyvault.auth.dto;

import com.familyvault.auth.domain.RoleName;

import jakarta.validation.constraints.NotNull;

public record UpdateFamilyMemberRoleRequest(
        @NotNull RoleName role
) {
}
