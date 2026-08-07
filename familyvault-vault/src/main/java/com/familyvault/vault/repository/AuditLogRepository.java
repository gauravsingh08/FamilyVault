package com.familyvault.vault.repository;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.vault.domain.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    Page<AuditLog> findByFamilyIdOrderByCreatedAtDesc(UUID familyId, Pageable pageable);
}
