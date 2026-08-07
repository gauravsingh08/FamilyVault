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

    boolean existsByFamilyIdAndCategoryAndDeletedFalse(UUID familyId, String category);

    long countByFamilyIdAndCategoryAndDeletedFalse(UUID familyId, String category);

    List<VaultItem> findByFamilyIdAndCreatedBy(UUID familyId, UUID createdBy);

    @Query("""
            select v.id from VaultItem v
            where v.familyId = :familyId and v.createdBy = :createdBy and v.deleted = false
            """)
    List<UUID> findIdsByFamilyIdAndCreatedBy(
            @Param("familyId") UUID familyId,
            @Param("createdBy") UUID createdBy
    );

    @Query("""
            select v from VaultItem v
            where v.familyId = :familyId
              and v.deleted = false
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

    @Query("""
            select v from VaultItem v
            where v.familyId = :familyId and v.deleted = true
            order by v.deletedAt desc
            """)
    List<VaultItem> findTrash(@Param("familyId") UUID familyId);

    @Query("""
            select v from VaultItem v
            where v.familyId = :familyId and v.deleted = false
            order by v.updatedAt desc
            """)
    List<VaultItem> findActiveByFamilyId(@Param("familyId") UUID familyId);
}
