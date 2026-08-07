package com.familyvault.auth.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.auth.domain.FamilyInvitation;
import com.familyvault.auth.domain.InvitationStatus;

public interface FamilyInvitationRepository extends JpaRepository<FamilyInvitation, UUID> {

    Optional<FamilyInvitation> findByToken(String token);

    @Query("""
            select i from FamilyInvitation i
            join fetch i.family
            join fetch i.role
            where i.token = :token
            """)
    Optional<FamilyInvitation> findByTokenWithFamilyAndRole(@Param("token") String token);

    @Query("""
            select i from FamilyInvitation i
            join fetch i.role
            where i.family.id = :familyId and i.status = :status
            order by i.createdAt desc
            """)
    List<FamilyInvitation> findByFamilyIdAndStatus(
            @Param("familyId") UUID familyId,
            @Param("status") InvitationStatus status
    );

    @Query("""
            select i from FamilyInvitation i
            join fetch i.role
            where i.family.id = :familyId
            order by i.createdAt desc
            """)
    List<FamilyInvitation> findByFamilyIdOrderByCreatedAtDesc(@Param("familyId") UUID familyId);

    boolean existsByFamily_IdAndInvitedEmailIgnoreCaseAndStatus(
            UUID familyId,
            String invitedEmail,
            InvitationStatus status
    );
}
