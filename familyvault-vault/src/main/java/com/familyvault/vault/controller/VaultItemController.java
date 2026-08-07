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

import com.familyvault.vault.dto.CreateVaultItemRequest;
import com.familyvault.vault.dto.ShareRequest;
import com.familyvault.vault.dto.ShareResponse;
import com.familyvault.vault.dto.UpdateVaultItemRequest;
import com.familyvault.vault.dto.VaultGroupResponse;
import com.familyvault.vault.dto.VaultItemResponse;
import com.familyvault.vault.dto.VaultItemSummaryResponse;
import com.familyvault.vault.security.VaultUserPrincipal;
import com.familyvault.vault.service.VaultGroupService;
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

    public VaultItemController(VaultService vaultService, VaultGroupService groupService) {
        this.vaultService = vaultService;
        this.groupService = groupService;
    }

    @GetMapping
    @Operation(summary = "List and search vault items for a family")
    public List<VaultItemSummaryResponse> list(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @RequestParam UUID familyId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) UUID groupId
    ) {
        return vaultService.list(principal, familyId, q, category, groupId);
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
    @Operation(summary = "Delete a vault item")
    public void delete(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        vaultService.delete(principal, id);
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
