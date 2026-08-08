package com.familyvault.auth.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.familyvault.auth.domain.FamilyMember;
import com.familyvault.auth.domain.User;
import com.familyvault.auth.dto.FamilyMembershipResponse;
import com.familyvault.auth.dto.FamilyResponse;
import com.familyvault.auth.dto.UserResponse;

@Mapper(componentModel = "spring")
public interface UserMapper {

    @Mapping(target = "families", source = "memberships")
    @Mapping(target = "hasProfileImage", source = "hasProfileImage")
    UserResponse toUserResponse(User user, List<FamilyMember> memberships, boolean hasProfileImage);

    @Mapping(target = "familyId", source = "family.id")
    @Mapping(target = "familyName", source = "family.name")
    @Mapping(target = "role", source = "role.name")
    FamilyMembershipResponse toMembershipResponse(FamilyMember member);

    List<FamilyMembershipResponse> toMembershipResponses(List<FamilyMember> members);

    @Mapping(target = "id", source = "family.id")
    @Mapping(target = "name", source = "family.name")
    @Mapping(target = "role", source = "role.name")
    @Mapping(target = "createdAt", source = "family.createdAt")
    FamilyResponse toFamilyResponse(FamilyMember member);

    List<FamilyResponse> toFamilyResponses(List<FamilyMember> members);
}
