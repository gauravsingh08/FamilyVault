package com.familyvault.vault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.vault.domain.VaultQrToken;

public interface VaultQrTokenRepository extends JpaRepository<VaultQrToken, UUID> {

    Optional<VaultQrToken> findByToken(String token);

    @Query("""
            select q from VaultQrToken q
            join fetch q.vaultItem
            where q.token = :token
            """)
    Optional<VaultQrToken> findByTokenWithItem(@Param("token") String token);

    List<VaultQrToken> findByVaultItemIdOrderByCreatedAtDesc(UUID vaultItemId);
}
