package com.familyvault.auth.dto;

import java.util.List;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean hasProfileImage,
        List<FamilyMembershipResponse> families
) {
}
