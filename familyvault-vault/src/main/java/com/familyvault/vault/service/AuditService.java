package com.familyvault.vault.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.familyvault.vault.domain.AuditAction;
import com.familyvault.vault.domain.AuditLog;
import com.familyvault.vault.dto.AuditLogResponse;
import com.familyvault.vault.dto.PageResponse;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.AuditLogRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(UUID familyId, UUID vaultItemId, UUID actorUserId, AuditAction action, String details) {
        AuditLog log = AuditLog.builder()
                .familyId(familyId)
                .vaultItemId(vaultItemId)
                .actorUserId(actorUserId)
                .action(action)
                .details(details)
                .build();
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(VaultUserPrincipal principal, UUID familyId, int page, int size) {
        requireFamilyAccess(principal, familyId);
        if (!principal.isOwnerOrAdmin(familyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only OWNER or ADMIN can view audit logs");
        }

        Page<AuditLog> result = auditLogRepository.findByFamilyIdOrderByCreatedAtDesc(
                familyId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))
        );

        return new PageResponse<>(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getFamilyId(),
                log.getVaultItemId(),
                log.getActorUserId(),
                log.getAction(),
                log.getDetails(),
                log.getCreatedAt()
        );
    }

    private void requireFamilyAccess(VaultUserPrincipal principal, UUID familyId) {
        if (!principal.belongsToFamily(familyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not a member of this family");
        }
    }
}
