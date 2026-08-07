package com.familyvault.auth.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.familyvault.auth.domain.InvitationStatus;
import com.familyvault.auth.dto.CreateInvitationRequest;
import com.familyvault.auth.dto.FamilyMemberResponse;
import com.familyvault.auth.dto.InvitationPreviewResponse;
import com.familyvault.auth.dto.InvitationResponse;
import com.familyvault.auth.security.UserPrincipal;
import com.familyvault.auth.service.InvitationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@Tag(name = "Family Invitations")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/api/auth/families/{familyId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Invite a member by email")
    public InvitationResponse invite(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @Valid @RequestBody CreateInvitationRequest request
    ) {
        return invitationService.invite(principal, familyId, request);
    }

    @GetMapping("/api/auth/families/{familyId}/invitations")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "List family invitations")
    public List<InvitationResponse> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @RequestParam(required = false) InvitationStatus status
    ) {
        return invitationService.list(principal, familyId, status);
    }

    @PostMapping("/api/auth/families/{familyId}/invitations/{invitationId}/resend")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Resend a family invitation (new token + expiry)")
    public InvitationResponse resend(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @PathVariable UUID invitationId
    ) {
        return invitationService.resend(principal, familyId, invitationId);
    }

    @DeleteMapping("/api/auth/families/{familyId}/invitations/{invitationId}")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Cancel a pending invitation")
    public InvitationResponse cancel(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID familyId,
            @PathVariable UUID invitationId
    ) {
        return invitationService.cancel(principal, familyId, invitationId);
    }

    @GetMapping("/api/auth/invitations/{token}")
    @Operation(summary = "Preview an invitation by token (public)")
    public InvitationPreviewResponse preview(@PathVariable String token) {
        return invitationService.preview(token);
    }

    @PostMapping("/api/auth/invitations/{token}/accept")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Accept an invitation for the current authenticated user")
    public FamilyMemberResponse accept(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String token
    ) {
        return invitationService.accept(principal, token);
    }
}
