package com.familyvault.auth.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.auth.domain.Family;
import com.familyvault.auth.domain.FamilyMember;
import com.familyvault.auth.domain.Role;
import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.dto.AuthResponse;
import com.familyvault.auth.dto.LoginRequest;
import com.familyvault.auth.dto.RefreshTokenRequest;
import com.familyvault.auth.dto.RegisterRequest;
import com.familyvault.auth.dto.UserResponse;
import com.familyvault.auth.exception.ApiException;
import com.familyvault.auth.mapper.UserMapper;
import com.familyvault.auth.repository.FamilyMemberRepository;
import com.familyvault.auth.repository.FamilyRepository;
import com.familyvault.auth.repository.RoleRepository;
import com.familyvault.auth.repository.UserProfileImageRepository;
import com.familyvault.auth.repository.UserRepository;
import com.familyvault.auth.security.JwtService;
import com.familyvault.auth.security.UserPrincipal;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final InvitationService invitationService;
    private final UserMapper userMapper;
    private final UserProfileImageRepository userProfileImageRepository;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            FamilyRepository familyRepository,
            FamilyMemberRepository familyMemberRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            InvitationService invitationService,
            UserMapper userMapper,
            UserProfileImageRepository userProfileImageRepository
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.familyRepository = familyRepository;
        this.familyMemberRepository = familyMemberRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.invitationService = invitationService;
        this.userMapper = userMapper;
        this.userProfileImageRepository = userProfileImageRepository;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        }

        boolean viaInvitation = StringUtils.hasText(request.invitationToken());
        if (!viaInvitation && !StringUtils.hasText(request.familyName())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Family name is required");
        }

        User user = User.builder()
                .email(request.email().trim().toLowerCase())
                .passwordHash(passwordEncoder.encode(request.password()))
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .build();
        userRepository.save(user);

        if (viaInvitation) {
            invitationService.acceptForNewUser(user, request.invitationToken());
        } else {
            Role ownerRole = roleRepository.findByName(RoleName.OWNER)
                    .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "OWNER role not configured"));

            Family family = Family.builder()
                    .name(request.familyName().trim())
                    .createdBy(user)
                    .build();
            familyRepository.save(family);

            FamilyMember membership = FamilyMember.builder()
                    .family(family)
                    .user(user)
                    .role(ownerRole)
                    .build();
            familyMemberRepository.save(membership);
        }

        return issueAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );

        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is disabled");
        }

        return issueAuthResponse(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        User user = refreshTokenService.validateAndRotate(request.refreshToken());
        if (!user.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is disabled");
        }
        return issueAuthResponse(user);
    }

    @Transactional
    public void logout(UserPrincipal principal) {
        refreshTokenService.revokeAllForUser(principal.getId());
    }

    @Transactional(readOnly = true)
    public UserResponse me(UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        List<FamilyMember> memberships = familyMemberRepository.findByUserIdWithFamilyAndRole(user.getId());
        boolean hasProfileImage = userProfileImageRepository.existsById(user.getId());
        return userMapper.toUserResponse(user, memberships, hasProfileImage);
    }

    private AuthResponse issueAuthResponse(User user) {
        List<FamilyMember> memberships = familyMemberRepository.findByUserIdWithFamilyAndRole(user.getId());
        List<RoleName> roles = memberships.stream()
                .map(member -> member.getRole().getName())
                .distinct()
                .toList();

        List<UUID> familyIds = memberships.stream()
                .map(member -> member.getFamily().getId())
                .distinct()
                .toList();
        List<Map<String, String>> familyRoles = memberships.stream()
                .map(member -> JwtService.familyRoleClaim(member.getFamily().getId(), member.getRole().getName()))
                .toList();

        String accessToken = jwtService.generateAccessToken(
                user.getId(),
                user.getEmail(),
                roles,
                familyIds,
                familyRoles
        );
        String refreshToken = refreshTokenService.issueToken(user);
        boolean hasProfileImage = userProfileImageRepository.existsById(user.getId());
        UserResponse userResponse = userMapper.toUserResponse(user, memberships, hasProfileImage);

        return new AuthResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtService.getAccessTokenExpirationMs(),
                userResponse
        );
    }
}
