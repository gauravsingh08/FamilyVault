package com.familyvault.auth.dto;

import java.util.UUID;

public record UserLookupResponse(
        UUID id,
        String email,
        String firstName,
        String lastName
) {
}
