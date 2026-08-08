package com.familyvault.vault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.vault.domain.VaultFavorite;

public interface VaultFavoriteRepository extends JpaRepository<VaultFavorite, UUID> {

    Optional<VaultFavorite> findByVaultItemIdAndUserId(UUID vaultItemId, UUID userId);

    boolean existsByVaultItemIdAndUserId(UUID vaultItemId, UUID userId);

    void deleteByVaultItemIdAndUserId(UUID vaultItemId, UUID userId);

    List<VaultFavorite> findByUserIdAndVaultItem_FamilyIdAndVaultItem_DeletedFalse(UUID userId, UUID familyId);

    List<VaultFavorite> findByUserId(UUID userId);
}
