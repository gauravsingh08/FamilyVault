package com.familyvault.auth.controller;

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

import com.familyvault.auth.dto.AddFamilyMemberRequest;
import com.familyvault.auth.dto.FamilyMemberResponse;
import com.familyvault.auth.dto.UpdateFamilyMemberRoleRequest;
import com.familyvault.auth.dto.UserLookupResponse;
import com.familyvault.auth.security.UserPrincipal;
import com.familyvault.auth.service.FamilyMemberService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/families/{familyId}")
@Tag(name = "Family Members")
@SecurityRequirement(name = "bearerAuth")
public class FamilyMemberController {

    private final FamilyMemberService familyMemberService;

    public FamilyMemberController(FamilyMemberService familyMemberService) {
        this.familyMemberService = familyMemberService;
    }

    @GetMapping("/members")
    @Operation(summary = "List members of a family")
    public List<FamilyMemberResponse> listMembers(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId
    ) {
        return familyMemberService.listMembers(principal, familyId);
    }

    @GetMapping("/members/lookup")
    @Operation(summary = "Lookup a registered user by email or user ID before adding")
    public UserLookupResponse lookup(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) UUID userId
    ) {
        return familyMemberService.lookup(principal, familyId, email, userId);
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a registered user to the family as ADMIN, MEMBER, or VIEWER")
    public FamilyMemberResponse addMember(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @Valid @RequestBody AddFamilyMemberRequest request
    ) {
        return familyMemberService.addMember(principal, familyId, request);
    }

    @PutMapping("/members/{userId}")
    @Operation(summary = "Update a family member role")
    public FamilyMemberResponse updateRole(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateFamilyMemberRoleRequest request
    ) {
        return familyMemberService.updateRole(principal, familyId, userId, request);
    }

    @DeleteMapping("/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a family member")
    public void removeMember(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @PathVariable UUID userId
    ) {
        familyMemberService.removeMember(principal, familyId, userId);
    }
}
