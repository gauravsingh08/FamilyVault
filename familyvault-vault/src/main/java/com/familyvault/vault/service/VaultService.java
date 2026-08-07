package com.familyvault.vault.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.vault.domain.AuditAction;
import com.familyvault.vault.domain.VaultItem;
import com.familyvault.vault.domain.VaultShare;
import com.familyvault.vault.dto.CreateVaultItemRequest;
import com.familyvault.vault.dto.ShareRequest;
import com.familyvault.vault.dto.ShareResponse;
import com.familyvault.vault.dto.UpdateVaultItemRequest;
import com.familyvault.vault.dto.VaultItemResponse;
import com.familyvault.vault.dto.VaultItemSummaryResponse;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.VaultGroupItemRepository;
import com.familyvault.vault.repository.VaultItemRepository;
import com.familyvault.vault.repository.VaultShareRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultService {

    private final VaultItemRepository vaultItemRepository;
    private final VaultShareRepository vaultShareRepository;
    private final VaultGroupItemRepository groupItemRepository;
    private final SecretEncryptionService encryptionService;
    private final VaultPermissionService permissionService;
    private final VaultCategoryService categoryService;
    private final VaultVisibilityService visibilityService;
    private final AuditService auditService;

    public VaultService(
            VaultItemRepository vaultItemRepository,
            VaultShareRepository vaultShareRepository,
            VaultGroupItemRepository groupItemRepository,
            SecretEncryptionService encryptionService,
            VaultPermissionService permissionService,
            VaultCategoryService categoryService,
            VaultVisibilityService visibilityService,
            AuditService auditService
    ) {
        this.vaultItemRepository = vaultItemRepository;
        this.vaultShareRepository = vaultShareRepository;
        this.groupItemRepository = groupItemRepository;
        this.encryptionService = encryptionService;
        this.permissionService = permissionService;
        this.categoryService = categoryService;
        this.visibilityService = visibilityService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<VaultItemSummaryResponse> list(
            VaultUserPrincipal principal,
            UUID familyId,
            String q,
            String category,
            UUID groupId
    ) {
        permissionService.requireFamilyAccess(principal, familyId);
        String query = StringUtils.hasText(q) ? q.trim() : "";
        String categoryFilter = StringUtils.hasText(category) ? categoryService.normalizeCode(category) : null;
        List<VaultItem> items = vaultItemRepository.search(familyId, query, categoryFilter);

        if (groupId != null) {
            Set<UUID> inGroup = Set.copyOf(groupItemRepository.findItemIdsByGroupId(groupId));
            items = items.stream().filter(item -> inGroup.contains(item.getId())).toList();
        }

        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, familyId);
        items = items.stream().filter(item -> !hidden.contains(item.getId())).toList();

        if (StringUtils.hasText(query) || categoryFilter != null || groupId != null) {
            StringBuilder details = new StringBuilder();
            if (StringUtils.hasText(query)) {
                details.append("q=").append(query);
            }
            if (categoryFilter != null) {
                if (!details.isEmpty()) {
                    details.append(", ");
                }
                details.append("category=").append(categoryFilter);
            }
            if (groupId != null) {
                if (!details.isEmpty()) {
                    details.append(", ");
                }
                details.append("groupId=").append(groupId);
            }
            auditService.record(familyId, null, principal.getId(), AuditAction.SEARCH, details.toString());
        }

        return items.stream().map(item -> toSummary(item, principal)).toList();
    }

    @Transactional
    public VaultItemResponse create(VaultUserPrincipal principal, CreateVaultItemRequest request) {
        permissionService.requireCanCreate(principal, request.familyId());
        String category = categoryService.normalizeCode(request.category());
        categoryService.requireValidCategory(request.familyId(), category);

        VaultItem item = VaultItem.builder()
                .familyId(request.familyId())
                .createdBy(principal.getId())
                .title(request.title().trim())
                .category(category)
                .username(trimToNull(request.username()))
                .secretEncrypted(encryptionService.encrypt(request.secret()))
                .notes(trimToNull(request.notes()))
                .url(trimToNull(request.url()))
                .build();
        vaultItemRepository.save(item);
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.CREATE, item.getTitle());
        return toDetail(item, principal, true);
    }

    @Transactional(readOnly = true)
    public VaultItemResponse get(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getItem(id);
        permissionService.requireView(principal, item);
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.VIEW, item.getTitle());
        return toDetail(item, principal, true);
    }

    @Transactional
    public VaultItemResponse update(VaultUserPrincipal principal, UUID id, UpdateVaultItemRequest request) {
        VaultItem item = getItem(id);
        permissionService.requireEdit(principal, item);
        String category = categoryService.normalizeCode(request.category());
        categoryService.requireValidCategory(item.getFamilyId(), category);

        item.setTitle(request.title().trim());
        item.setCategory(category);
        item.setUsername(trimToNull(request.username()));
        item.setSecretEncrypted(encryptionService.encrypt(request.secret()));
        item.setNotes(trimToNull(request.notes()));
        item.setUrl(trimToNull(request.url()));
        vaultItemRepository.save(item);

        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.UPDATE, item.getTitle());
        return toDetail(item, principal, true);
    }

    @Transactional
    public void delete(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getItem(id);
        permissionService.requireDelete(principal, item);
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.DELETE, item.getTitle());
        vaultItemRepository.delete(item);
    }

    @Transactional
    public ShareResponse share(VaultUserPrincipal principal, UUID itemId, ShareRequest request) {
        VaultItem item = getItem(itemId);
        permissionService.requireShare(principal, item);
        permissionService.requireFamilyAccess(principal, item.getFamilyId());

        if (request.userId().equals(principal.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot share an item with yourself");
        }

        VaultShare share = vaultShareRepository.findByVaultItemIdAndSharedWithUserId(itemId, request.userId())
                .orElseGet(() -> VaultShare.builder()
                        .vaultItem(item)
                        .sharedWithUserId(request.userId())
                        .sharedBy(principal.getId())
                        .build());
        share.setPermission(request.permission());
        share.setSharedBy(principal.getId());
        share.setVaultItem(item);
        vaultShareRepository.save(share);

        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.SHARE,
                "user=" + request.userId() + ", permission=" + request.permission()
        );
        return toShareResponse(share);
    }

    @Transactional
    public void unshare(VaultUserPrincipal principal, UUID itemId, UUID userId) {
        VaultItem item = getItem(itemId);
        permissionService.requireShare(principal, item);
        vaultShareRepository.deleteByVaultItemIdAndSharedWithUserId(itemId, userId);
        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.UNSHARE,
                "user=" + userId
        );
    }

    @Transactional(readOnly = true)
    public List<ShareResponse> listShares(VaultUserPrincipal principal, UUID itemId) {
        VaultItem item = getItem(itemId);
        permissionService.requireShare(principal, item);
        return vaultShareRepository.findByVaultItemId(itemId).stream()
                .map(this::toShareResponse)
                .toList();
    }

    private VaultItem getItem(UUID id) {
        return vaultItemRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vault item not found"));
    }

    private VaultItemSummaryResponse toSummary(VaultItem item, VaultUserPrincipal principal) {
        return new VaultItemSummaryResponse(
                item.getId(),
                item.getFamilyId(),
                item.getCreatedBy(),
                item.getTitle(),
                item.getCategory(),
                item.getUsername(),
                item.getUrl(),
                permissionService.canEdit(principal, item),
                permissionService.canShare(principal, item),
                permissionService.canDelete(principal, item),
                item.getUpdatedAt()
        );
    }

    private VaultItemResponse toDetail(VaultItem item, VaultUserPrincipal principal, boolean includeSecret) {
        String secret = includeSecret ? encryptionService.decrypt(item.getSecretEncrypted()) : null;
        return new VaultItemResponse(
                item.getId(),
                item.getFamilyId(),
                item.getCreatedBy(),
                item.getTitle(),
                item.getCategory(),
                item.getUsername(),
                secret,
                item.getNotes(),
                item.getUrl(),
                permissionService.canEdit(principal, item),
                permissionService.canShare(principal, item),
                permissionService.canDelete(principal, item),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }

    private ShareResponse toShareResponse(VaultShare share) {
        return new ShareResponse(
                share.getId(),
                share.getVaultItem().getId(),
                share.getSharedWithUserId(),
                share.getPermission(),
                share.getSharedBy(),
                share.getCreatedAt()
        );
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
