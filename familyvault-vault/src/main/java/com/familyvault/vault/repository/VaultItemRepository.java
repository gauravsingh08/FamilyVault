package com.familyvault.vault.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.familyvault.vault.domain.VaultItem;

public interface VaultItemRepository extends JpaRepository<VaultItem, UUID> {

    Optional<VaultItem> findByIdAndFamilyId(UUID id, UUID familyId);

    boolean existsByFamilyIdAndCategory(UUID familyId, String category);

    long countByFamilyIdAndCategory(UUID familyId, String category);

    List<VaultItem> findByFamilyIdAndCreatedBy(UUID familyId, UUID createdBy);

    @Query("""
            select v.id from VaultItem v
            where v.familyId = :familyId and v.createdBy = :createdBy
            """)
    List<UUID> findIdsByFamilyIdAndCreatedBy(
            @Param("familyId") UUID familyId,
            @Param("createdBy") UUID createdBy
    );

    @Query("""
            select v from VaultItem v
            where v.familyId = :familyId
              and (:category is null or v.category = :category)
              and (
                   :q = ''
                   or lower(v.title) like lower(concat('%', :q, '%'))
                   or lower(coalesce(v.username, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(v.notes, '')) like lower(concat('%', :q, '%'))
              )
            order by v.updatedAt desc
            """)
    List<VaultItem> search(
            @Param("familyId") UUID familyId,
            @Param("q") String q,
            @Param("category") String category
    );
}
