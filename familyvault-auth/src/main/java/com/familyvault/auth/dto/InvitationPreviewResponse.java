package com.familyvault.auth.dto;

import java.time.Instant;
import java.util.UUID;

import com.familyvault.auth.domain.InvitationStatus;
import com.familyvault.auth.domain.RoleName;

public record InvitationPreviewResponse(
        UUID id,
        UUID familyId,
        String familyName,
        String invitedEmail,
        RoleName role,
        InvitationStatus status,
        Instant expiresAt,
        boolean accountExists
) {
}
