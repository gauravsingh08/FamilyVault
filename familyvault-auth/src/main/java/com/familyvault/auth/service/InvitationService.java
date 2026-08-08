package com.familyvault.auth.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.auth.domain.AuthAuditAction;
import com.familyvault.auth.domain.Family;
import com.familyvault.auth.domain.FamilyInvitation;
import com.familyvault.auth.domain.FamilyMember;
import com.familyvault.auth.domain.InvitationStatus;
import com.familyvault.auth.domain.Role;
import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.dto.CreateInvitationRequest;
import com.familyvault.auth.dto.FamilyMemberResponse;
import com.familyvault.auth.dto.InvitationPreviewResponse;
import com.familyvault.auth.dto.InvitationResponse;
import com.familyvault.auth.exception.ApiException;
import com.familyvault.auth.repository.FamilyInvitationRepository;
import com.familyvault.auth.repository.FamilyMemberRepository;
import com.familyvault.auth.repository.FamilyRepository;
import com.familyvault.auth.repository.RoleRepository;
import com.familyvault.auth.repository.UserRepository;
import com.familyvault.auth.security.UserPrincipal;

@Service
public class InvitationService {

    private static final EnumSet<RoleName> ASSIGNABLE_ROLES = EnumSet.of(
            RoleName.ADMIN,
            RoleName.MEMBER,
            RoleName.VIEWER
    );
    private static final int DEFAULT_EXPIRY_DAYS = 7;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final FamilyInvitationRepository invitationRepository;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuthAuditService authAuditService;

    public InvitationService(
            FamilyInvitationRepository invitationRepository,
            FamilyRepository familyRepository,
            FamilyMemberRepository familyMemberRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            AuthAuditService authAuditService
    ) {
        this.invitationRepository = invitationRepository;
        this.familyRepository = familyRepository;
        this.familyMemberRepository = familyMemberRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.authAuditService = authAuditService;
    }

    @Transactional
    public InvitationResponse invite(UserPrincipal principal, UUID familyId, CreateInvitationRequest request) {
        requireOwnerOrAdmin(principal.getId(), familyId);
        validateAssignableRole(request.role());

        String email = request.email().trim().toLowerCase();
        Family family = familyRepository.findById(familyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Family not found"));

        userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
            if (familyMemberRepository.existsByFamily_IdAndUser_Id(familyId, user.getId())) {
                throw new ApiException(HttpStatus.CONFLICT, "User is already a member of this family");
            }
        });

        if (invitationRepository.existsByFamily_IdAndInvitedEmailIgnoreCaseAndStatus(
                familyId, email, InvitationStatus.PENDING)) {
            throw new ApiException(HttpStatus.CONFLICT, "A pending invitation already exists for this email");
        }

        Role role = roleRepository.findByName(request.role())
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Role not configured"));

        FamilyInvitation invitation = FamilyInvitation.builder()
                .family(family)
                .invitedEmail(email)
                .invitedBy(principal.getId())
                .role(role)
                .token(generateToken())
                .status(InvitationStatus.PENDING)
                .expiresAt(Instant.now().plus(DEFAULT_EXPIRY_DAYS, ChronoUnit.DAYS))
                .build();
        invitationRepository.save(invitation);

        authAuditService.record(
                familyId,
                principal.getId(),
                AuthAuditAction.INVITATION_SENT,
                "email=" + email + ", role=" + request.role() + ", token=" + invitation.getToken()
        );

        return toResponse(invitation);
    }

    @Transactional
    public List<InvitationResponse> list(UserPrincipal principal, UUID familyId, InvitationStatus status) {
        requireOwnerOrAdmin(principal.getId(), familyId);
        List<FamilyInvitation> invitations = status != null
                ? invitationRepository.findByFamilyIdAndStatus(familyId, status)
                : invitationRepository.findByFamilyIdOrderByCreatedAtDesc(familyId);
        return invitations.stream()
                .map(this::refreshExpired)
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public InvitationResponse resend(UserPrincipal principal, UUID familyId, UUID invitationId) {
        requireOwnerOrAdmin(principal.getId(), familyId);
        FamilyInvitation invitation = getFamilyInvitation(familyId, invitationId);
        refreshExpired(invitation);
        if (invitation.getStatus() != InvitationStatus.PENDING && invitation.getStatus() != InvitationStatus.EXPIRED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending or expired invitations can be resent");
        }

        invitation.setToken(generateToken());
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpiresAt(Instant.now().plus(DEFAULT_EXPIRY_DAYS, ChronoUnit.DAYS));
        invitationRepository.save(invitation);

        authAuditService.record(
                familyId,
                principal.getId(),
                AuthAuditAction.INVITATION_SENT,
                "email=" + invitation.getInvitedEmail() + ", role=" + invitation.getRole().getName()
                        + ", token=" + invitation.getToken() + ", resent=true"
        );
        return toResponse(invitation);
    }

    @Transactional
    public InvitationResponse cancel(UserPrincipal principal, UUID familyId, UUID invitationId) {
        requireOwnerOrAdmin(principal.getId(), familyId);
        FamilyInvitation invitation = getFamilyInvitation(familyId, invitationId);
        refreshExpired(invitation);
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending invitations can be cancelled");
        }

        invitation.setStatus(InvitationStatus.CANCELLED);
        invitationRepository.save(invitation);

        authAuditService.record(
                familyId,
                principal.getId(),
                AuthAuditAction.INVITATION_CANCELLED,
                "email=" + invitation.getInvitedEmail()
        );
        return toResponse(invitation);
    }

    @Transactional
    public InvitationPreviewResponse preview(String token) {
        FamilyInvitation invitation = invitationRepository.findByTokenWithFamilyAndRole(token)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Invitation not found"));
        refreshExpired(invitation);
        boolean accountExists = userRepository.existsByEmailIgnoreCase(invitation.getInvitedEmail());
        return new InvitationPreviewResponse(
                invitation.getId(),
                invitation.getFamily().getId(),
                invitation.getFamily().getName(),
                invitation.getInvitedEmail(),
                invitation.getRole().getName(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                accountExists
        );
    }

    @Transactional
    public FamilyMemberResponse accept(UserPrincipal principal, String token) {
        FamilyInvitation invitation = invitationRepository.findByTokenWithFamilyAndRole(token)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Invitation not found"));
        refreshExpired(invitation);
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invitation is " + invitation.getStatus());
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        if (!user.getEmail().equalsIgnoreCase(invitation.getInvitedEmail())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "This invitation was sent to a different email address");
        }

        FamilyMember membership = acceptInvitation(invitation, user);
        return toMemberResponse(membership);
    }

    @Transactional
    public FamilyMember acceptForNewUser(User user, String token) {
        if (!StringUtils.hasText(token)) {
            return null;
        }
        FamilyInvitation invitation = invitationRepository.findByTokenWithFamilyAndRole(token.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid invitation token"));
        refreshExpired(invitation);
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invitation is " + invitation.getStatus());
        }
        if (!user.getEmail().equalsIgnoreCase(invitation.getInvitedEmail())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Registration email must match the invitation email");
        }
        return acceptInvitation(invitation, user);
    }

    private FamilyMember acceptInvitation(FamilyInvitation invitation, User user) {
        UUID familyId = invitation.getFamily().getId();
        if (familyMemberRepository.existsByFamily_IdAndUser_Id(familyId, user.getId())) {
            invitation.setStatus(InvitationStatus.ACCEPTED);
            invitationRepository.save(invitation);
            throw new ApiException(HttpStatus.CONFLICT, "User is already a member of this family");
        }

        FamilyMember membership = FamilyMember.builder()
                .family(invitation.getFamily())
                .user(user)
                .role(invitation.getRole())
                .build();
        familyMemberRepository.save(membership);

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        authAuditService.record(
                familyId,
                user.getId(),
                AuthAuditAction.INVITATION_ACCEPTED,
                "email=" + invitation.getInvitedEmail() + ", role=" + invitation.getRole().getName()
        );
        return membership;
    }

    private FamilyInvitation getFamilyInvitation(UUID familyId, UUID invitationId) {
        FamilyInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Invitation not found"));
        if (!invitation.getFamily().getId().equals(familyId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Invitation not found");
        }
        return invitation;
    }

    private FamilyInvitation refreshExpired(FamilyInvitation invitation) {
        if (invitation.getStatus() == InvitationStatus.PENDING
                && invitation.getExpiresAt().isBefore(Instant.now())) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
        }
        return invitation;
    }

    private void requireOwnerOrAdmin(UUID userId, UUID familyId) {
        FamilyMember membership = familyMemberRepository.findByFamilyIdAndUserId(familyId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "You are not a member of this family"));
        RoleName role = membership.getRole().getName();
        if (role != RoleName.OWNER && role != RoleName.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only OWNER or ADMIN can manage invitations");
        }
    }

    private void validateAssignableRole(RoleName role) {
        if (role == null || !ASSIGNABLE_ROLES.contains(role)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Assignable roles are ADMIN, MEMBER, or VIEWER");
        }
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private InvitationResponse toResponse(FamilyInvitation invitation) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getFamily().getId(),
                invitation.getFamily().getName(),
                invitation.getInvitedEmail(),
                invitation.getInvitedBy(),
                invitation.getRole().getName(),
                invitation.getToken(),
                invitation.getStatus(),
                invitation.getExpiresAt(),
                invitation.getCreatedAt()
        );
    }

    private FamilyMemberResponse toMemberResponse(FamilyMember membership) {
        User user = membership.getUser();
        return new FamilyMemberResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                membership.getRole().getName(),
                membership.getJoinedAt()
        );
    }
}
