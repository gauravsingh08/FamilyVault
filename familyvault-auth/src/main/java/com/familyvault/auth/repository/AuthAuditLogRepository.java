package com.familyvault.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.auth.domain.AuthAuditLog;

import java.util.UUID;

public interface AuthAuditLogRepository extends JpaRepository<AuthAuditLog, UUID> {
}
