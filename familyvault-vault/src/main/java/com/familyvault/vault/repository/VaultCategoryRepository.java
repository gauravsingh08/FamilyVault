package com.familyvault.vault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.vault.domain.VaultCategoryDef;

public interface VaultCategoryRepository extends JpaRepository<VaultCategoryDef, UUID> {

    @Query("""
            select c from VaultCategoryDef c
            where c.familyId is null or c.familyId = :familyId
            order by c.system desc, c.label asc
            """)
    List<VaultCategoryDef> findAvailableForFamily(@Param("familyId") UUID familyId);

    @Query("""
            select c from VaultCategoryDef c
            where c.code = :code
              and (c.familyId is null or c.familyId = :familyId)
            order by c.system asc
            """)
    List<VaultCategoryDef> findByCodeForFamily(@Param("familyId") UUID familyId, @Param("code") String code);

    Optional<VaultCategoryDef> findByIdAndFamilyId(UUID id, UUID familyId);

    boolean existsByFamilyIdAndCodeIgnoreCase(UUID familyId, String code);
}
