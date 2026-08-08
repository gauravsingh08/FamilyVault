package com.familyvault.vault.dto;

import java.util.UUID;

import com.familyvault.vault.domain.QrType;

public record QrRedeemResponse(
        UUID vaultItemId,
        String title,
        String username,
        String secret,
        String url,
        QrType qrType
) {
}
