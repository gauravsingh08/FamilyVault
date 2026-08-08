package com.familyvault.vault.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.vault.domain.AuditAction;
import com.familyvault.vault.domain.QrType;
import com.familyvault.vault.domain.VaultItem;
import com.familyvault.vault.domain.VaultQrToken;
import com.familyvault.vault.dto.CreateQrRequest;
import com.familyvault.vault.dto.QrRedeemResponse;
import com.familyvault.vault.dto.QrTokenResponse;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.VaultQrTokenRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultQrService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int DEFAULT_EXPIRY_DAYS = 1;

    private final VaultQrTokenRepository qrTokenRepository;
    private final VaultService vaultService;
    private final VaultPermissionService permissionService;
    private final SecretEncryptionService encryptionService;
    private final AuditService auditService;

    public VaultQrService(
            VaultQrTokenRepository qrTokenRepository,
            VaultService vaultService,
            VaultPermissionService permissionService,
            SecretEncryptionService encryptionService,
            AuditService auditService
    ) {
        this.qrTokenRepository = qrTokenRepository;
        this.vaultService = vaultService;
        this.permissionService = permissionService;
        this.encryptionService = encryptionService;
        this.auditService = auditService;
    }

    @Transactional
    public QrTokenResponse generate(VaultUserPrincipal principal, UUID itemId, CreateQrRequest request) {
        VaultItem item = vaultService.getActiveItem(itemId);
        permissionService.requireShare(principal, item);

        int expiryDays = request.expiresInDays() != null ? request.expiresInDays() : DEFAULT_EXPIRY_DAYS;
        Integer maxUses = request.maxUses();
        if (request.qrType() == QrType.SECURE_SHARE && maxUses == null) {
            maxUses = 1;
        }

        String token = generateToken();
        VaultQrToken qrToken = VaultQrToken.builder()
                .vaultItem(item)
                .familyId(item.getFamilyId())
                .token(token)
                .qrType(request.qrType())
                .createdBy(principal.getId())
                .expiresAt(Instant.now().plus(expiryDays, ChronoUnit.DAYS))
                .maxUses(maxUses)
                .useCount(0)
                .revoked(false)
                .build();
        qrTokenRepository.save(qrToken);

        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.QR_GENERATED,
                "type=" + request.qrType() + ", token=" + token
        );
        return toResponse(qrToken, item);
    }

    @Transactional(readOnly = true)
    public List<QrTokenResponse> list(VaultUserPrincipal principal, UUID itemId) {
        VaultItem item = vaultService.getActiveItem(itemId);
        permissionService.requireShare(principal, item);
        return qrTokenRepository.findByVaultItemIdOrderByCreatedAtDesc(itemId).stream()
                .map(token -> toResponse(token, item))
                .toList();
    }

    @Transactional
    public QrTokenResponse revoke(VaultUserPrincipal principal, UUID itemId, UUID qrId) {
        VaultItem item = vaultService.getActiveItem(itemId);
        permissionService.requireShare(principal, item);
        VaultQrToken qrToken = qrTokenRepository.findById(qrId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QR token not found"));
        if (!qrToken.getVaultItem().getId().equals(itemId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "QR token not found");
        }
        qrToken.setRevoked(true);
        qrToken.setRevokedAt(Instant.now());
        qrTokenRepository.save(qrToken);
        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.QR_REVOKED,
                "token=" + qrToken.getToken()
        );
        return toResponse(qrToken, item);
    }

    @Transactional
    public QrTokenResponse regenerate(VaultUserPrincipal principal, UUID itemId, UUID qrId) {
        VaultItem item = vaultService.getActiveItem(itemId);
        permissionService.requireShare(principal, item);
        VaultQrToken existing = qrTokenRepository.findById(qrId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QR token not found"));
        if (!existing.getVaultItem().getId().equals(itemId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "QR token not found");
        }
        existing.setRevoked(true);
        existing.setRevokedAt(Instant.now());
        qrTokenRepository.save(existing);

        CreateQrRequest request = new CreateQrRequest(
                existing.getQrType(),
                Math.max(1, (int) ChronoUnit.DAYS.between(Instant.now(), existing.getExpiresAt())),
                existing.getMaxUses()
        );
        return generate(principal, itemId, request);
    }

    @Transactional
    public QrRedeemResponse redeem(String token) {
        VaultQrToken qrToken = qrTokenRepository.findByTokenWithItem(token)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "QR token not found"));

        if (qrToken.isRevoked()) {
            throw new ApiException(HttpStatus.GONE, "QR token has been revoked");
        }
        if (qrToken.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.GONE, "QR token has expired");
        }
        if (qrToken.getMaxUses() != null && qrToken.getUseCount() >= qrToken.getMaxUses()) {
            throw new ApiException(HttpStatus.GONE, "QR token usage limit reached");
        }
        if (qrToken.getQrType() != QrType.SECURE_SHARE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only secure share QR tokens can be redeemed");
        }

        VaultItem item = qrToken.getVaultItem();
        if (item.isDeleted()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Vault item not found");
        }

        qrToken.setUseCount(qrToken.getUseCount() + 1);
        qrTokenRepository.save(qrToken);

        auditService.record(
                item.getFamilyId(),
                item.getId(),
                qrToken.getCreatedBy(),
                AuditAction.QR_USED,
                "token=" + token + ", useCount=" + qrToken.getUseCount()
        );

        return new QrRedeemResponse(
                item.getId(),
                item.getTitle(),
                item.getUsername(),
                encryptionService.decrypt(item.getSecretEncrypted()),
                item.getUrl(),
                qrToken.getQrType()
        );
    }

    private QrTokenResponse toResponse(VaultQrToken qrToken, VaultItem item) {
        String payload = buildPayload(qrToken, item);
        return new QrTokenResponse(
                qrToken.getId(),
                item.getId(),
                qrToken.getQrType(),
                qrToken.getToken(),
                payload,
                qrToken.getExpiresAt(),
                qrToken.getMaxUses(),
                qrToken.getUseCount(),
                qrToken.isRevoked(),
                qrToken.getCreatedAt()
        );
    }

    private String buildPayload(VaultQrToken qrToken, VaultItem item) {
        return switch (qrToken.getQrType()) {
            case WIFI -> buildWifiPayload(item);
            case URL -> StringUtils.hasText(item.getUrl()) ? item.getUrl().trim() : "";
            case SECURE_SHARE -> qrToken.getToken();
        };
    }

    private String buildWifiPayload(VaultItem item) {
        String ssid = StringUtils.hasText(item.getUsername()) ? item.getUsername().trim() : item.getTitle().trim();
        String password = encryptionService.decrypt(item.getSecretEncrypted());
        return "WIFI:T:WPA;S:" + escapeWifi(ssid) + ";P:" + escapeWifi(password) + ";;";
    }

    private String escapeWifi(String value) {
        return value
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace(":", "\\:")
                .replace("\"", "\\\"");
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes).toLowerCase(Locale.ROOT);
    }
}
