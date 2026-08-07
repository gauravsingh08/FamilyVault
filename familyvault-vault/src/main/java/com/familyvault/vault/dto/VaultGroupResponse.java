package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VaultGroupResponse(
        UUID id,
        UUID familyId,
        String name,
        String description,
        String color,
        String icon,
        boolean restricted,
        UUID createdBy,
        int itemCount,
        List<UUID> memberUserIds,
        Instant createdAt,
        Instant updatedAt
) {
}
