package com.familyvault.auth.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.familyvault.auth.domain.AuthAuditAction;
import com.familyvault.auth.domain.AuthAuditLog;
import com.familyvault.auth.repository.AuthAuditLogRepository;

@Service
public class AuthAuditService {

    private final AuthAuditLogRepository authAuditLogRepository;

    public AuthAuditService(AuthAuditLogRepository authAuditLogRepository) {
        this.authAuditLogRepository = authAuditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID familyId, UUID actorUserId, AuthAuditAction action, String details) {
        AuthAuditLog log = AuthAuditLog.builder()
                .familyId(familyId)
                .actorUserId(actorUserId)
                .action(action)
                .details(details)
                .build();
        authAuditLogRepository.save(log);
    }
}
