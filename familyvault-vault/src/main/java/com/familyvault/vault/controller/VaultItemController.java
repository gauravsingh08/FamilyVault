package com.familyvault.vault.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.familyvault.vault.dto.CreateQrRequest;
import com.familyvault.vault.dto.CreateVaultItemRequest;
import com.familyvault.vault.dto.PasswordHealthResponse;
import com.familyvault.vault.dto.PasswordHistoryResponse;
import com.familyvault.vault.dto.QrTokenResponse;
import com.familyvault.vault.dto.ShareRequest;
import com.familyvault.vault.dto.ShareResponse;
import com.familyvault.vault.dto.UpdateExpiryRequest;
import com.familyvault.vault.dto.UpdateVaultItemRequest;
import com.familyvault.vault.dto.VaultGroupResponse;
import com.familyvault.vault.dto.VaultItemResponse;
import com.familyvault.vault.dto.VaultItemSummaryResponse;
import com.familyvault.vault.security.VaultUserPrincipal;
import com.familyvault.vault.service.VaultGroupService;
import com.familyvault.vault.service.VaultQrService;
import com.familyvault.vault.service.VaultService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/vault/items")
@Tag(name = "Vault Items")
@SecurityRequirement(name = "bearerAuth")
public class VaultItemController {

    private final VaultService vaultService;
    private final VaultGroupService groupService;
    private final VaultQrService qrService;

    public VaultItemController(
            VaultService vaultService,
            VaultGroupService groupService,
            VaultQrService qrService
    ) {
        this.vaultService = vaultService;
        this.groupService = groupService;
        this.qrService = qrService;
    }

    @GetMapping
    @Operation(summary = "List and search vault items for a family")
    public List<VaultItemSummaryResponse> list(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @RequestParam UUID familyId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) UUID groupId,
            @RequestParam(required = false) Boolean favoritesOnly
    ) {
        return vaultService.list(principal, familyId, q, category, groupId, favoritesOnly);
    }

    @GetMapping("/trash")
    @Operation(summary = "List trashed vault items")
    public List<VaultItemSummaryResponse> listTrash(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @RequestParam UUID familyId
    ) {
        return vaultService.listTrash(principal, familyId);
    }

    @GetMapping("/health")
    @Operation(summary = "Password health dashboard for a family (no plaintext passwords returned)")
    public PasswordHealthResponse passwordHealth(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @RequestParam UUID familyId
    ) {
        return vaultService.passwordHealth(principal, familyId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a vault item")
    public VaultItemResponse create(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @Valid @RequestBody CreateVaultItemRequest request
    ) {
        return vaultService.create(principal, request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get vault item details (includes decrypted secret)")
    public VaultItemResponse get(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return vaultService.get(principal, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a vault item")
    public VaultItemResponse update(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateVaultItemRequest request
    ) {
        return vaultService.update(principal, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Move a vault item to trash")
    public void delete(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        vaultService.moveToTrash(principal, id);
    }

    @PostMapping("/{id}/restore")
    @Operation(summary = "Restore a vault item from trash")
    public VaultItemResponse restore(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return vaultService.restoreFromTrash(principal, id);
    }

    @DeleteMapping("/{id}/permanent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Permanently delete a trashed vault item (OWNER/ADMIN)")
    public void permanentDelete(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        vaultService.permanentDelete(principal, id);
    }

    @PostMapping("/{id}/favorite")
    @Operation(summary = "Toggle favorite for the current user")
    public VaultItemResponse toggleFavorite(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return vaultService.toggleFavorite(principal, id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "List password history timeline (no plaintext passwords)")
    public List<PasswordHistoryResponse> history(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return vaultService.listHistory(principal, id);
    }

    @PostMapping("/{id}/history/{historyId}/restore")
    @Operation(summary = "Restore a previous password from history")
    public VaultItemResponse restorePassword(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID historyId
    ) {
        return vaultService.restorePassword(principal, id, historyId);
    }

    @PutMapping("/{id}/expiry")
    @Operation(summary = "Update password expiration settings")
    public VaultItemResponse updateExpiry(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateExpiryRequest request
    ) {
        return vaultService.updateExpiry(principal, id, request);
    }

    @PostMapping("/{id}/qr")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Generate a QR payload/token for a vault item")
    public QrTokenResponse generateQr(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody CreateQrRequest request
    ) {
        return qrService.generate(principal, id, request);
    }

    @GetMapping("/{id}/qr")
    @Operation(summary = "List QR tokens for a vault item")
    public List<QrTokenResponse> listQr(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return qrService.list(principal, id);
    }

    @PostMapping("/{id}/qr/{qrId}/revoke")
    @Operation(summary = "Revoke a QR token")
    public QrTokenResponse revokeQr(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID qrId
    ) {
        return qrService.revoke(principal, id, qrId);
    }

    @PostMapping("/{id}/qr/{qrId}/regenerate")
    @Operation(summary = "Regenerate a QR token")
    public QrTokenResponse regenerateQr(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID qrId
    ) {
        return qrService.regenerate(principal, id, qrId);
    }

    @GetMapping("/{id}/groups")
    @Operation(summary = "List groups containing a vault item")
    public List<VaultGroupResponse> listGroups(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return groupService.listForItem(principal, id);
    }

    @GetMapping("/{id}/shares")
    @Operation(summary = "List shares for a vault item")
    public List<ShareResponse> listShares(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return vaultService.listShares(principal, id);
    }

    @PostMapping("/{id}/shares")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Share a vault item with a family member")
    public ShareResponse share(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody ShareRequest request
    ) {
        return vaultService.share(principal, id, request);
    }

    @DeleteMapping("/{id}/shares/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a vault item share")
    public void unshare(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID userId
    ) {
        vaultService.unshare(principal, id, userId);
    }
}
