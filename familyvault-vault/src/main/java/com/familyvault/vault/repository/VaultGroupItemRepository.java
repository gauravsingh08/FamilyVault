package com.familyvault.vault.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.vault.domain.VaultGroupItem;

public interface VaultGroupItemRepository extends JpaRepository<VaultGroupItem, VaultGroupItem.VaultGroupItemId> {

    List<VaultGroupItem> findByGroupId(UUID groupId);

    List<VaultGroupItem> findByVaultItemId(UUID vaultItemId);

    List<VaultGroupItem> findByGroupIdIn(Collection<UUID> groupIds);

    void deleteByGroupIdAndVaultItemId(UUID groupId, UUID vaultItemId);

    boolean existsByGroupIdAndVaultItemId(UUID groupId, UUID vaultItemId);

    long countByGroupId(UUID groupId);

    @Query("""
            select gi.vaultItemId from VaultGroupItem gi
            where gi.groupId = :groupId
            """)
    List<UUID> findItemIdsByGroupId(@Param("groupId") UUID groupId);

    @Query("""
            select distinct gi.vaultItemId from VaultGroupItem gi
            join VaultGroup g on g.id = gi.groupId
            where g.familyId = :familyId and g.restricted = true
            """)
    List<UUID> findRestrictedItemIds(@Param("familyId") UUID familyId);

    @Query("""
            select distinct gi.vaultItemId from VaultGroupItem gi
            join VaultGroup g on g.id = gi.groupId
            join VaultGroupMember gm on gm.groupId = g.id
            where g.familyId = :familyId
              and g.restricted = true
              and gm.userId = :userId
            """)
    List<UUID> findRestrictedItemIdsVisibleToUser(
            @Param("familyId") UUID familyId,
            @Param("userId") UUID userId
    );

    @Query("""
            select distinct gi.vaultItemId from VaultGroupItem gi
            join VaultGroup g on g.id = gi.groupId
            where g.familyId = :familyId
              and g.restricted = true
              and g.createdBy = :userId
            """)
    List<UUID> findRestrictedItemIdsCreatedByUser(
            @Param("familyId") UUID familyId,
            @Param("userId") UUID userId
    );
}
