package com.familyvault.auth.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.auth.domain.RoleName;

public record FamilyMemberResponse(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        RoleName role,
        Instant joinedAt
) {
}
