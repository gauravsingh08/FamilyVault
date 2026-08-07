package com.familyvault.auth.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.familyvault.auth.domain.Family;
import com.familyvault.auth.domain.FamilyMember;
import com.familyvault.auth.domain.Role;
import com.familyvault.auth.domain.RoleName;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.dto.CreateFamilyRequest;
import com.familyvault.auth.dto.FamilyResponse;
import com.familyvault.auth.exception.ApiException;
import com.familyvault.auth.mapper.UserMapper;
import com.familyvault.auth.repository.FamilyMemberRepository;
import com.familyvault.auth.repository.FamilyRepository;
import com.familyvault.auth.repository.RoleRepository;
import com.familyvault.auth.repository.UserRepository;
import com.familyvault.auth.security.UserPrincipal;

@Service
public class FamilyService {

    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;

    public FamilyService(
            FamilyRepository familyRepository,
            FamilyMemberRepository familyMemberRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserMapper userMapper
    ) {
        this.familyRepository = familyRepository;
        this.familyMemberRepository = familyMemberRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userMapper = userMapper;
    }

    @Transactional(readOnly = true)
    public List<FamilyResponse> listMyFamilies(UserPrincipal principal) {
        List<FamilyMember> memberships = familyMemberRepository.findByUserIdWithFamilyAndRole(principal.getId());
        return userMapper.toFamilyResponses(memberships);
    }

    @Transactional
    public FamilyResponse createFamily(UserPrincipal principal, CreateFamilyRequest request) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        Role ownerRole = roleRepository.findByName(RoleName.OWNER)
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "OWNER role not configured"));

        Family family = Family.builder()
                .name(request.name().trim())
                .createdBy(user)
                .build();
        familyRepository.save(family);

        FamilyMember membership = FamilyMember.builder()
                .family(family)
                .user(user)
                .role(ownerRole)
                .build();
        familyMemberRepository.save(membership);

        return userMapper.toFamilyResponse(membership);
    }
}
