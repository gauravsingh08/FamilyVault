package com.familyvault.vault.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.familyvault.vault.dto.QrRedeemResponse;
import com.familyvault.vault.service.VaultQrService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/vault/qr")
@Tag(name = "Vault QR")
public class VaultQrController {

    private final VaultQrService qrService;

    public VaultQrController(VaultQrService qrService) {
        this.qrService = qrService;
    }

    @GetMapping("/{token}")
    @Operation(summary = "Redeem a secure-share QR token (public, temporary)")
    public QrRedeemResponse redeem(@PathVariable String token) {
        return qrService.redeem(token);
    }
}
