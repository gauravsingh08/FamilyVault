package com.familyvault.auth.dto;

import java.util.UUID;

import com.familyvault.auth.domain.RoleName;

import jakarta.validation.constraints.NotNull;

public record AddFamilyMemberRequest(
        String email,
        UUID userId,
        @NotNull RoleName role
) {
}
