package com.familyvault.vault.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.vault.domain.SharePermission;
import com.familyvault.vault.domain.VaultGroupMember;

public interface VaultGroupMemberRepository extends JpaRepository<VaultGroupMember, VaultGroupMember.VaultGroupMemberId> {

    List<VaultGroupMember> findByGroupId(UUID groupId);

    List<VaultGroupMember> findByGroupIdIn(Collection<UUID> groupIds);

    Optional<VaultGroupMember> findByGroupIdAndUserId(UUID groupId, UUID userId);

    void deleteByGroupIdAndUserId(UUID groupId, UUID userId);

    @Query("""
            select case when count(gm) > 0 then true else false end
            from VaultGroupMember gm
            join VaultGroupItem gi on gi.groupId = gm.groupId
            where gi.vaultItemId = :itemId
              and gm.userId = :userId
              and gm.permission = :permission
            """)
    boolean hasItemPermission(
            @Param("itemId") UUID itemId,
            @Param("userId") UUID userId,
            @Param("permission") SharePermission permission
    );

    @Query("""
            select case when count(gm) > 0 then true else false end
            from VaultGroupMember gm
            join VaultGroupItem gi on gi.groupId = gm.groupId
            join VaultGroup g on g.id = gm.groupId
            where gi.vaultItemId = :itemId
              and gm.userId = :userId
              and g.restricted = true
            """)
    boolean isAssignedToRestrictedItem(
            @Param("itemId") UUID itemId,
            @Param("userId") UUID userId
    );
}
