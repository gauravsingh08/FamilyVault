package com.familyvault.auth.dto;

import com.familyvault.auth.domain.RoleName;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateInvitationRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull RoleName role
) {
}
