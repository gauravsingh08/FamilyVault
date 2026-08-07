package com.familyvault.vault.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.vault.domain.PasswordHistory;

public interface PasswordHistoryRepository extends JpaRepository<PasswordHistory, UUID> {

    @Query("""
            select h from PasswordHistory h
            where h.vaultItem.id = :vaultItemId
            order by h.changedAt desc
            """)
    List<PasswordHistory> findByVaultItemIdOrderByChangedAtDesc(@Param("vaultItemId") UUID vaultItemId);

    void deleteByVaultItemId(UUID vaultItemId);
}
