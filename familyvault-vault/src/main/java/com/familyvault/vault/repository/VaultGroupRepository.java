package com.familyvault.vault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.vault.domain.VaultGroup;

public interface VaultGroupRepository extends JpaRepository<VaultGroup, UUID> {

    List<VaultGroup> findByFamilyIdOrderByNameAsc(UUID familyId);

    Optional<VaultGroup> findByIdAndFamilyId(UUID id, UUID familyId);
}
