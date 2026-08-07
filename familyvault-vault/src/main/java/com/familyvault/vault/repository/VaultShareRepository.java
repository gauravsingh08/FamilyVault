package com.familyvault.vault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.vault.domain.VaultShare;

public interface VaultShareRepository extends JpaRepository<VaultShare, UUID> {

    List<VaultShare> findByVaultItemId(UUID vaultItemId);

    List<VaultShare> findBySharedWithUserId(UUID sharedWithUserId);

    Optional<VaultShare> findByVaultItemIdAndSharedWithUserId(UUID vaultItemId, UUID sharedWithUserId);

    void deleteByVaultItemIdAndSharedWithUserId(UUID vaultItemId, UUID sharedWithUserId);

    boolean existsByVaultItemIdAndSharedWithUserId(UUID vaultItemId, UUID sharedWithUserId);
}
