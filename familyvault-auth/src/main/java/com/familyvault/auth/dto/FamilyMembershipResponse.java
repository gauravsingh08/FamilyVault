package com.familyvault.auth.dto;

import java.util.UUID;

import com.familyvault.auth.domain.RoleName;

public record FamilyMembershipResponse(
        UUID familyId,
        String familyName,
        RoleName role
) {
}
