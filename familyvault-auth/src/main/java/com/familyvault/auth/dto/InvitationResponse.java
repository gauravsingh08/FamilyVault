package com.familyvault.auth.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.auth.domain.InvitationStatus;
import com.familyvault.auth.domain.RoleName;

public record InvitationResponse(
        UUID id,
        UUID familyId,
        String familyName,
        String invitedEmail,
        UUID invitedBy,
        RoleName role,
        String token,
        InvitationStatus status,
        Instant expiresAt,
        Instant createdAt
) {
}
