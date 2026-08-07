package com.familyvault.vault.service;

import java.util.UUID;

import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.familyvault.vault.domain.SharePermission;
import com.familyvault.vault.domain.VaultItem;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.VaultGroupMemberRepository;
import com.familyvault.vault.repository.VaultShareRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultPermissionService {

    private final VaultShareRepository vaultShareRepository;
    private final VaultGroupMemberRepository groupMemberRepository;
    private final VaultVisibilityService visibilityService;

    public VaultPermissionService(
            VaultShareRepository vaultShareRepository,
            VaultGroupMemberRepository groupMemberRepository,
            @Lazy VaultVisibilityService visibilityService
    ) {
        this.vaultShareRepository = vaultShareRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.visibilityService = visibilityService;
    }

    public void requireFamilyAccess(VaultUserPrincipal principal, UUID familyId) {
        if (!principal.belongsToFamily(familyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not a member of this family");
        }
    }

    public void requireCanCreate(VaultUserPrincipal principal, UUID familyId) {
        requireFamilyAccess(principal, familyId);
        if (!principal.canCreateCredentials(familyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "VIEWER role cannot add credentials");
        }
    }

    public boolean canView(VaultUserPrincipal principal, VaultItem item) {
        if (!principal.belongsToFamily(item.getFamilyId())) {
            return false;
        }
        if (principal.isOwnerOrAdmin(item.getFamilyId())) {
            return true;
        }
        if (!visibilityService.isRestricted(item.getId())) {
            return true;
        }
        if (item.getCreatedBy().equals(principal.getId())) {
            return true;
        }
        if (groupMemberRepository.isAssignedToRestrictedItem(item.getId(), principal.getId())) {
            return true;
        }
        return vaultShareRepository.existsByVaultItemIdAndSharedWithUserId(item.getId(), principal.getId());
    }

    public boolean canEdit(VaultUserPrincipal principal, VaultItem item) {
        if (!principal.belongsToFamily(item.getFamilyId()) || principal.isViewer(item.getFamilyId())) {
            return false;
        }
        if (!canView(principal, item)) {
            return false;
        }
        if (principal.isOwnerOrAdmin(item.getFamilyId())) {
            return true;
        }
        if (item.getCreatedBy().equals(principal.getId())) {
            return true;
        }
        if (groupMemberRepository.hasItemPermission(item.getId(), principal.getId(), SharePermission.EDIT)) {
            return true;
        }
        return vaultShareRepository.findByVaultItemIdAndSharedWithUserId(item.getId(), principal.getId())
                .map(share -> share.getPermission() == SharePermission.EDIT)
                .orElse(false);
    }

    public boolean canShare(VaultUserPrincipal principal, VaultItem item) {
        if (!principal.belongsToFamily(item.getFamilyId()) || principal.isViewer(item.getFamilyId())) {
            return false;
        }
        if (!canView(principal, item)) {
            return false;
        }
        return principal.isOwnerOrAdmin(item.getFamilyId()) || item.getCreatedBy().equals(principal.getId());
    }

    public boolean canDelete(VaultUserPrincipal principal, VaultItem item) {
        if (!principal.belongsToFamily(item.getFamilyId()) || principal.isViewer(item.getFamilyId())) {
            return false;
        }
        if (!canView(principal, item)) {
            return false;
        }
        return principal.isOwnerOrAdmin(item.getFamilyId()) || item.getCreatedBy().equals(principal.getId());
    }

    public void requireView(VaultUserPrincipal principal, VaultItem item) {
        if (!canView(principal, item)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this vault item");
        }
    }

    public void requireEdit(VaultUserPrincipal principal, VaultItem item) {
        if (!canEdit(principal, item)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot edit this vault item");
        }
    }

    public void requireShare(VaultUserPrincipal principal, VaultItem item) {
        if (!canShare(principal, item)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot share this vault item");
        }
    }

    public void requireDelete(VaultUserPrincipal principal, VaultItem item) {
        if (!(principal.isOwnerOrAdmin(item.getFamilyId()) || item.getCreatedBy().equals(principal.getId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot delete this vault item");
        }
        if (!canView(principal, item)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot delete this vault item");
        }
    }

    public void requireManageGroups(VaultUserPrincipal principal, UUID familyId) {
        requireFamilyAccess(principal, familyId);
        if (principal.isViewer(familyId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "VIEWER role cannot manage groups");
        }
    }
}
