package com.familyvault.vault.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.familyvault.vault.domain.PasswordStrength;

public record PasswordHealthResponse(
        int weakCount,
        int mediumCount,
        int strongCount,
        int duplicateCount,
        int reusedCount,
        List<HealthItem> weakPasswords,
        List<HealthItem> mediumPasswords,
        List<HealthItem> strongPasswords,
        List<DuplicateGroup> duplicatePasswords,
        List<DuplicateGroup> reusedPasswords
) {
    public record HealthItem(
            UUID id,
            String title,
            String category,
            PasswordStrength strength,
            String recommendation
    ) {
    }

    public record DuplicateGroup(
            String recommendation,
            List<HealthItem> items
    ) {
    }
}
