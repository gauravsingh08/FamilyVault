package com.familyvault.auth.service;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.auth.domain.Family;
import com.familyvault.auth.domain.FamilyMember;
import com.familyvault.auth.domain.Role;
import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.dto.AddFamilyMemberRequest;
import com.familyvault.auth.dto.FamilyMemberResponse;
import com.familyvault.auth.dto.UpdateFamilyMemberRoleRequest;
import com.familyvault.auth.dto.UserLookupResponse;
import com.familyvault.auth.exception.ApiException;
import com.familyvault.auth.repository.FamilyMemberRepository;
import com.familyvault.auth.repository.FamilyRepository;
import com.familyvault.auth.repository.RoleRepository;
import com.familyvault.auth.repository.UserRepository;
import com.familyvault.auth.security.UserPrincipal;

@Service
public class FamilyMemberService {

    private static final EnumSet<RoleName> ASSIGNABLE_ROLES = EnumSet.of(
            RoleName.ADMIN,
            RoleName.MEMBER,
            RoleName.VIEWER
    );

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public FamilyMemberService(
            FamilyRepository familyRepository,
            FamilyMemberRepository familyMemberRepository,
            UserRepository userRepository,
            RoleRepository roleRepository
    ) {
        this.familyRepository = familyRepository;
        this.familyMemberRepository = familyMemberRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Transactional(readOnly = true)
    public UserLookupResponse lookup(UserPrincipal principal, UUID familyId, String email, UUID userId) {
        requireOwnerOrAdmin(principal.getId(), familyId);

        if (!StringUtils.hasText(email) && userId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide email or userId");
        }

        User user;
        if (userId != null) {
            user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found. They must register first."));
        } else {
            user = userRepository.findByEmailIgnoreCase(email.trim())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found. They must register first."));
        }

        return new UserLookupResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName());
    }

    @Transactional(readOnly = true)
    public List<FamilyMemberResponse> listMembers(UserPrincipal principal, UUID familyId) {
        requireFamilyMember(principal.getId(), familyId);
        return familyMemberRepository.findByFamilyIdWithUserAndRole(familyId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public FamilyMemberResponse addMember(UserPrincipal principal, UUID familyId, AddFamilyMemberRequest request) {
        requireOwnerOrAdmin(principal.getId(), familyId);
        validateAssignableRole(request.role());

        if (!StringUtils.hasText(request.email()) && request.userId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Provide email or userId");
        }

        Family family = familyRepository.findById(familyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Family not found"));

        User user;
        if (request.userId() != null) {
            user = userRepository.findById(request.userId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found. They must register first."));
        } else {
            user = userRepository.findByEmailIgnoreCase(request.email().trim())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found. They must register first."));
        }

        if (familyMemberRepository.existsByFamily_IdAndUser_Id(familyId, user.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "User is already a member of this family");
        }

        Role role = roleRepository.findByName(request.role())
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Role not configured"));

        FamilyMember membership = FamilyMember.builder()
                .family(family)
                .user(user)
                .role(role)
                .build();
        familyMemberRepository.save(membership);

        return toResponse(membership);
    }

    @Transactional
    public FamilyMemberResponse updateRole(
            UserPrincipal principal,
            UUID familyId,
            UUID memberUserId,
            UpdateFamilyMemberRoleRequest request
    ) {
        requireOwnerOrAdmin(principal.getId(), familyId);
        validateAssignableRole(request.role());

        FamilyMember membership = familyMemberRepository.findByFamilyIdAndUserId(familyId, memberUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Family member not found"));

        if (membership.getRole().getName() == RoleName.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot change the OWNER role");
        }

        Role role = roleRepository.findByName(request.role())
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Role not configured"));
        membership.setRole(role);
        familyMemberRepository.save(membership);

        return toResponse(membership);
    }

    @Transactional
    public void removeMember(UserPrincipal principal, UUID familyId, UUID memberUserId) {
        requireOwnerOrAdmin(principal.getId(), familyId);

        FamilyMember membership = familyMemberRepository.findByFamilyIdAndUserId(familyId, memberUserId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Family member not found"));

        if (membership.getRole().getName() == RoleName.OWNER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot remove the family OWNER");
        }

        if (memberUserId.equals(principal.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use leave-family flow to remove yourself");
        }

        familyMemberRepository.delete(membership);
    }

    private void requireFamilyMember(UUID userId, UUID familyId) {
        if (!familyMemberRepository.existsByFamily_IdAndUser_Id(familyId, userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not a member of this family");
        }
    }

    private void requireOwnerOrAdmin(UUID userId, UUID familyId) {
        FamilyMember membership = familyMemberRepository.findByFamilyIdAndUserId(familyId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "You are not a member of this family"));

        RoleName role = membership.getRole().getName();
        if (role != RoleName.OWNER && role != RoleName.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only OWNER or ADMIN can manage family members");
        }
    }

    private void validateAssignableRole(RoleName role) {
        if (role == null || !ASSIGNABLE_ROLES.contains(role)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Assignable roles are ADMIN, MEMBER, or VIEWER");
        }
    }

    private FamilyMemberResponse toResponse(FamilyMember membership) {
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
