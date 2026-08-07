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

import com.familyvault.vault.dto.AssignGroupMemberRequest;
import com.familyvault.vault.dto.CreateVaultGroupRequest;
import com.familyvault.vault.dto.UpdateVaultGroupRequest;
import com.familyvault.vault.dto.VaultGroupMemberResponse;
import com.familyvault.vault.dto.VaultGroupResponse;
import com.familyvault.vault.security.VaultUserPrincipal;
import com.familyvault.vault.service.VaultGroupService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/vault/groups")
@Tag(name = "Vault Groups")
@SecurityRequirement(name = "bearerAuth")
public class VaultGroupController {

    private final VaultGroupService groupService;

    public VaultGroupController(VaultGroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping
    @Operation(summary = "List groups for a family")
    public List<VaultGroupResponse> list(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @RequestParam UUID familyId
    ) {
        return groupService.list(principal, familyId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a vault group")
    public VaultGroupResponse create(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @Valid @RequestBody CreateVaultGroupRequest request
    ) {
        return groupService.create(principal, request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a vault group")
    public VaultGroupResponse get(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return groupService.get(principal, id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a vault group")
    public VaultGroupResponse update(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateVaultGroupRequest request
    ) {
        return groupService.update(principal, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a vault group")
    public void delete(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        groupService.delete(principal, id);
    }

    @GetMapping("/{id}/items")
    @Operation(summary = "List credential ids in a group")
    public List<UUID> listItems(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return groupService.listItemIds(principal, id);
    }

    @PostMapping("/{id}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Add a credential to a group")
    public void addItem(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID itemId
    ) {
        groupService.addItem(principal, id, itemId);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a credential from a group")
    public void removeItem(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID itemId
    ) {
        groupService.removeItem(principal, id, itemId);
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "List members assigned to a group")
    public List<VaultGroupMemberResponse> listMembers(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return groupService.listMembers(principal, id);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Assign a member to a group")
    public VaultGroupMemberResponse assignMember(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody AssignGroupMemberRequest request
    ) {
        return groupService.assignMember(principal, id, request);
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unassign a member from a group")
    public void unassignMember(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id,
            @PathVariable UUID userId
    ) {
        groupService.unassignMember(principal, id, userId);
    }
}
