package com.familyvault.auth.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.auth.domain.FamilyMember;

public interface FamilyMemberRepository extends JpaRepository<FamilyMember, UUID> {

    @Query("""
            select fm from FamilyMember fm
            join fetch fm.family
            join fetch fm.role
            where fm.user.id = :userId
            """)
    List<FamilyMember> findByUserIdWithFamilyAndRole(@Param("userId") UUID userId);

    @Query("""
            select fm from FamilyMember fm
            join fetch fm.user
            join fetch fm.role
            where fm.family.id = :familyId
            order by fm.joinedAt asc
            """)
    List<FamilyMember> findByFamilyIdWithUserAndRole(@Param("familyId") UUID familyId);

    @Query("""
            select fm from FamilyMember fm
            join fetch fm.user
            join fetch fm.role
            where fm.family.id = :familyId and fm.user.id = :userId
            """)
    Optional<FamilyMember> findByFamilyIdAndUserId(@Param("familyId") UUID familyId, @Param("userId") UUID userId);

    boolean existsByFamily_IdAndUser_Id(UUID familyId, UUID userId);
}
