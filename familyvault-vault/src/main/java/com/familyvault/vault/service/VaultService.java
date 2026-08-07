package com.familyvault.vault.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.vault.domain.AuditAction;
import com.familyvault.vault.domain.PasswordHistory;
import com.familyvault.vault.domain.PasswordStrength;
import com.familyvault.vault.domain.VaultFavorite;
import com.familyvault.vault.domain.VaultItem;
import com.familyvault.vault.domain.VaultShare;
import com.familyvault.vault.dto.CreateVaultItemRequest;
import com.familyvault.vault.dto.PasswordHealthResponse;
import com.familyvault.vault.dto.PasswordHistoryResponse;
import com.familyvault.vault.dto.ShareRequest;
import com.familyvault.vault.dto.ShareResponse;
import com.familyvault.vault.dto.UpdateExpiryRequest;
import com.familyvault.vault.dto.UpdateVaultItemRequest;
import com.familyvault.vault.dto.VaultItemResponse;
import com.familyvault.vault.dto.VaultItemSummaryResponse;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.PasswordHistoryRepository;
import com.familyvault.vault.repository.VaultFavoriteRepository;
import com.familyvault.vault.repository.VaultGroupItemRepository;
import com.familyvault.vault.repository.VaultItemRepository;
import com.familyvault.vault.repository.VaultQrTokenRepository;
import com.familyvault.vault.repository.VaultShareRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultService {

    private final VaultItemRepository vaultItemRepository;
    private final VaultShareRepository vaultShareRepository;
    private final VaultGroupItemRepository groupItemRepository;
    private final VaultFavoriteRepository favoriteRepository;
    private final PasswordHistoryRepository passwordHistoryRepository;
    private final VaultQrTokenRepository qrTokenRepository;
    private final SecretEncryptionService encryptionService;
    private final VaultPermissionService permissionService;
    private final VaultCategoryService categoryService;
    private final VaultVisibilityService visibilityService;
    private final PasswordHealthAnalyzer healthAnalyzer;
    private final AuditService auditService;

    public VaultService(
            VaultItemRepository vaultItemRepository,
            VaultShareRepository vaultShareRepository,
            VaultGroupItemRepository groupItemRepository,
            VaultFavoriteRepository favoriteRepository,
            PasswordHistoryRepository passwordHistoryRepository,
            VaultQrTokenRepository qrTokenRepository,
            SecretEncryptionService encryptionService,
            VaultPermissionService permissionService,
            VaultCategoryService categoryService,
            VaultVisibilityService visibilityService,
            PasswordHealthAnalyzer healthAnalyzer,
            AuditService auditService
    ) {
        this.vaultItemRepository = vaultItemRepository;
        this.vaultShareRepository = vaultShareRepository;
        this.groupItemRepository = groupItemRepository;
        this.favoriteRepository = favoriteRepository;
        this.passwordHistoryRepository = passwordHistoryRepository;
        this.qrTokenRepository = qrTokenRepository;
        this.encryptionService = encryptionService;
        this.permissionService = permissionService;
        this.categoryService = categoryService;
        this.visibilityService = visibilityService;
        this.healthAnalyzer = healthAnalyzer;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<VaultItemSummaryResponse> list(
            VaultUserPrincipal principal,
            UUID familyId,
            String q,
            String category,
            UUID groupId,
            Boolean favoritesOnly
    ) {
        permissionService.requireFamilyAccess(principal, familyId);
        String query = StringUtils.hasText(q) ? q.trim() : "";
        String categoryFilter = StringUtils.hasText(category) ? categoryService.normalizeCode(category) : null;
        List<VaultItem> items = vaultItemRepository.search(familyId, query, categoryFilter);

        if (groupId != null) {
            Set<UUID> inGroup = Set.copyOf(groupItemRepository.findItemIdsByGroupId(groupId));
            items = items.stream().filter(item -> inGroup.contains(item.getId())).toList();
        }

        Set<UUID> favoriteIds = favoriteIds(principal.getId(), items);
        if (Boolean.TRUE.equals(favoritesOnly)) {
            items = items.stream().filter(item -> favoriteIds.contains(item.getId())).toList();
        }

        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, familyId);
        items = items.stream().filter(item -> !hidden.contains(item.getId())).toList();

        if (StringUtils.hasText(query) || categoryFilter != null || groupId != null || Boolean.TRUE.equals(favoritesOnly)) {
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
            if (Boolean.TRUE.equals(favoritesOnly)) {
                if (!details.isEmpty()) {
                    details.append(", ");
                }
                details.append("favorites=true");
            }
            auditService.record(familyId, null, principal.getId(), AuditAction.SEARCH, details.toString());
        }

        return items.stream().map(item -> toSummary(item, principal, favoriteIds.contains(item.getId()))).toList();
    }

    @Transactional
    public VaultItemResponse create(VaultUserPrincipal principal, CreateVaultItemRequest request) {
        permissionService.requireCanCreate(principal, request.familyId());
        String category = categoryService.normalizeCode(request.category());
        categoryService.requireValidCategory(request.familyId(), category);

        String encrypted = encryptionService.encrypt(request.secret());
        VaultItem item = VaultItem.builder()
                .familyId(request.familyId())
                .createdBy(principal.getId())
                .title(request.title().trim())
                .category(category)
                .username(trimToNull(request.username()))
                .secretEncrypted(encrypted)
                .notes(trimToNull(request.notes()))
                .url(trimToNull(request.url()))
                .expiresAt(request.expiresAt())
                .remindBeforeDays(request.remindBeforeDays())
                .deleted(false)
                .build();
        vaultItemRepository.save(item);
        appendHistory(item, encrypted, principal.getId());
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.CREATE, item.getTitle());
        return toDetail(item, principal, true, false);
    }

    @Transactional(readOnly = true)
    public VaultItemResponse get(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getItem(id);
        if (item.isDeleted()) {
            requireTrashAccess(principal, item);
        } else {
            permissionService.requireView(principal, item);
        }
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.VIEW, item.getTitle());
        boolean favorite = favoriteRepository.existsByVaultItemIdAndUserId(item.getId(), principal.getId());
        return toDetail(item, principal, true, favorite);
    }

    @Transactional
    public VaultItemResponse update(VaultUserPrincipal principal, UUID id, UpdateVaultItemRequest request) {
        VaultItem item = getActiveItem(id);
        permissionService.requireEdit(principal, item);
        String category = categoryService.normalizeCode(request.category());
        categoryService.requireValidCategory(item.getFamilyId(), category);

        String previousEncrypted = item.getSecretEncrypted();
        String previousSecret = encryptionService.decrypt(previousEncrypted);
        boolean passwordChanged = !previousSecret.equals(request.secret());
        String newEncrypted = encryptionService.encrypt(request.secret());

        item.setTitle(request.title().trim());
        item.setCategory(category);
        item.setUsername(trimToNull(request.username()));
        item.setSecretEncrypted(newEncrypted);
        item.setNotes(trimToNull(request.notes()));
        item.setUrl(trimToNull(request.url()));
        item.setExpiresAt(request.expiresAt());
        item.setRemindBeforeDays(request.remindBeforeDays());
        vaultItemRepository.save(item);

        if (passwordChanged) {
            appendHistory(item, previousEncrypted, principal.getId());
            auditService.record(
                    item.getFamilyId(),
                    item.getId(),
                    principal.getId(),
                    AuditAction.PASSWORD_UPDATED,
                    item.getTitle()
            );
        }
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.UPDATE, item.getTitle());
        boolean favorite = favoriteRepository.existsByVaultItemIdAndUserId(item.getId(), principal.getId());
        return toDetail(item, principal, true, favorite);
    }

    @Transactional
    public void moveToTrash(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getActiveItem(id);
        permissionService.requireDelete(principal, item);
        item.setDeleted(true);
        item.setDeletedAt(Instant.now());
        item.setDeletedBy(principal.getId());
        vaultItemRepository.save(item);
        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.MOVED_TO_TRASH,
                item.getTitle()
        );
    }

    @Transactional(readOnly = true)
    public List<VaultItemSummaryResponse> listTrash(VaultUserPrincipal principal, UUID familyId) {
        permissionService.requireFamilyAccess(principal, familyId);
        List<VaultItem> items = vaultItemRepository.findTrash(familyId).stream()
                .filter(item -> canSeeTrashItem(principal, item))
                .toList();
        Set<UUID> favoriteIds = favoriteIds(principal.getId(), items);
        return items.stream()
                .map(item -> toSummary(item, principal, favoriteIds.contains(item.getId())))
                .toList();
    }

    @Transactional
    public VaultItemResponse restoreFromTrash(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getItem(id);
        if (!item.isDeleted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Item is not in trash");
        }
        if (!(principal.isOwnerOrAdmin(item.getFamilyId()) || item.getCreatedBy().equals(principal.getId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the creator or OWNER/ADMIN can restore");
        }
        permissionService.requireFamilyAccess(principal, item.getFamilyId());

        item.setDeleted(false);
        item.setDeletedAt(null);
        item.setDeletedBy(null);
        vaultItemRepository.save(item);
        auditService.record(item.getFamilyId(), item.getId(), principal.getId(), AuditAction.RESTORED, item.getTitle());
        boolean favorite = favoriteRepository.existsByVaultItemIdAndUserId(item.getId(), principal.getId());
        return toDetail(item, principal, true, favorite);
    }

    @Transactional
    public void permanentDelete(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getItem(id);
        if (!item.isDeleted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Move the item to trash before permanently deleting");
        }
        if (!principal.isOwnerOrAdmin(item.getFamilyId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only OWNER or ADMIN can permanently delete");
        }
        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.PERMANENT_DELETE,
                item.getTitle()
        );
        passwordHistoryRepository.deleteByVaultItemId(item.getId());
        vaultItemRepository.delete(item);
    }

    @Transactional
    public VaultItemResponse toggleFavorite(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getActiveItem(id);
        permissionService.requireView(principal, item);
        var existing = favoriteRepository.findByVaultItemIdAndUserId(id, principal.getId());
        boolean favorite;
        if (existing.isPresent()) {
            favoriteRepository.delete(existing.get());
            favorite = false;
        } else {
            favoriteRepository.save(VaultFavorite.builder()
                    .vaultItem(item)
                    .userId(principal.getId())
                    .build());
            favorite = true;
        }
        return toDetail(item, principal, true, favorite);
    }

    @Transactional(readOnly = true)
    public List<PasswordHistoryResponse> listHistory(VaultUserPrincipal principal, UUID id) {
        VaultItem item = getItem(id);
        if (item.isDeleted()) {
            requireTrashAccess(principal, item);
        } else {
            permissionService.requireView(principal, item);
        }
        return passwordHistoryRepository.findByVaultItemIdOrderByChangedAtDesc(id).stream()
                .map(h -> new PasswordHistoryResponse(
                        h.getId(),
                        item.getId(),
                        h.getChangedBy(),
                        h.getChangedAt()
                ))
                .toList();
    }

    @Transactional
    public VaultItemResponse restorePassword(VaultUserPrincipal principal, UUID itemId, UUID historyId) {
        VaultItem item = getActiveItem(itemId);
        if (!(principal.isOwnerOrAdmin(item.getFamilyId()) || item.getCreatedBy().equals(principal.getId()))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only OWNER or the credential creator can restore passwords");
        }
        permissionService.requireView(principal, item);

        PasswordHistory history = passwordHistoryRepository.findById(historyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Password history entry not found"));
        if (!history.getVaultItem().getId().equals(itemId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Password history entry not found");
        }

        String currentEncrypted = item.getSecretEncrypted();
        appendHistory(item, currentEncrypted, principal.getId());
        item.setSecretEncrypted(history.getEncryptedPassword());
        vaultItemRepository.save(item);

        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.PASSWORD_RESTORED,
                "historyId=" + historyId
        );
        boolean favorite = favoriteRepository.existsByVaultItemIdAndUserId(item.getId(), principal.getId());
        return toDetail(item, principal, true, favorite);
    }

    @Transactional
    public VaultItemResponse updateExpiry(VaultUserPrincipal principal, UUID id, UpdateExpiryRequest request) {
        VaultItem item = getActiveItem(id);
        permissionService.requireEdit(principal, item);
        item.setExpiresAt(request.expiresAt());
        item.setRemindBeforeDays(request.remindBeforeDays());
        vaultItemRepository.save(item);
        auditService.record(
                item.getFamilyId(),
                item.getId(),
                principal.getId(),
                AuditAction.PASSWORD_EXPIRY_UPDATED,
                "expiresAt=" + request.expiresAt() + ", remindBeforeDays=" + request.remindBeforeDays()
        );
        boolean favorite = favoriteRepository.existsByVaultItemIdAndUserId(item.getId(), principal.getId());
        return toDetail(item, principal, true, favorite);
    }

    @Transactional(readOnly = true)
    public PasswordHealthResponse passwordHealth(VaultUserPrincipal principal, UUID familyId) {
        permissionService.requireFamilyAccess(principal, familyId);
        List<VaultItem> items = vaultItemRepository.findActiveByFamilyId(familyId).stream()
                .filter(item -> permissionService.canView(principal, item))
                .toList();

        List<PasswordHealthResponse.HealthItem> weak = new ArrayList<>();
        List<PasswordHealthResponse.HealthItem> medium = new ArrayList<>();
        List<PasswordHealthResponse.HealthItem> strong = new ArrayList<>();

        Map<String, List<VaultItem>> bySecret = new LinkedHashMap<>();
        Map<UUID, Map<String, List<VaultItem>>> byUserSecret = new HashMap<>();

        for (VaultItem item : items) {
            String secret = encryptionService.decrypt(item.getSecretEncrypted());
            PasswordStrength strength = healthAnalyzer.analyze(secret);
            PasswordHealthResponse.HealthItem healthItem = new PasswordHealthResponse.HealthItem(
                    item.getId(),
                    item.getTitle(),
                    item.getCategory(),
                    strength,
                    healthAnalyzer.recommendation(strength)
            );
            switch (strength) {
                case WEAK -> weak.add(healthItem);
                case MEDIUM -> medium.add(healthItem);
                case STRONG -> strong.add(healthItem);
            }
            bySecret.computeIfAbsent(secret, ignored -> new ArrayList<>()).add(item);
            byUserSecret
                    .computeIfAbsent(item.getCreatedBy(), ignored -> new HashMap<>())
                    .computeIfAbsent(secret, ignored -> new ArrayList<>())
                    .add(item);
        }

        List<PasswordHealthResponse.DuplicateGroup> duplicates = bySecret.values().stream()
                .filter(group -> group.size() > 1)
                .map(group -> new PasswordHealthResponse.DuplicateGroup(
                        "Change duplicated passwords so each credential is unique in the family",
                        group.stream().map(this::toHealthItem).toList()
                ))
                .toList();

        List<PasswordHealthResponse.DuplicateGroup> reused = new ArrayList<>();
        for (Map<String, List<VaultItem>> userMap : byUserSecret.values()) {
            for (List<VaultItem> group : userMap.values()) {
                if (group.size() > 1) {
                    reused.add(new PasswordHealthResponse.DuplicateGroup(
                            "Avoid reusing the same password across your credentials",
                            group.stream().map(this::toHealthItem).toList()
                    ));
                }
            }
        }

        int duplicateItemCount = duplicates.stream().mapToInt(g -> g.items().size()).sum();
        int reusedItemCount = reused.stream().mapToInt(g -> g.items().size()).sum();

        return new PasswordHealthResponse(
                weak.size(),
                medium.size(),
                strong.size(),
                duplicateItemCount,
                reusedItemCount,
                weak,
                medium,
                strong,
                duplicates,
                reused
        );
    }

    @Transactional
    public ShareResponse share(VaultUserPrincipal principal, UUID itemId, ShareRequest request) {
        VaultItem item = getActiveItem(itemId);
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
        VaultItem item = getActiveItem(itemId);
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
        VaultItem item = getActiveItem(itemId);
        permissionService.requireShare(principal, item);
        return vaultShareRepository.findByVaultItemId(itemId).stream()
                .map(this::toShareResponse)
                .toList();
    }

    public VaultItem getActiveItem(UUID id) {
        VaultItem item = getItem(id);
        if (item.isDeleted()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Vault item not found");
        }
        return item;
    }

    public VaultItem getItem(UUID id) {
        return vaultItemRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vault item not found"));
    }

    private void appendHistory(VaultItem item, String encryptedPassword, UUID changedBy) {
        passwordHistoryRepository.save(PasswordHistory.builder()
                .vaultItem(item)
                .encryptedPassword(encryptedPassword)
                .changedBy(changedBy)
                .build());
    }

    private Set<UUID> favoriteIds(UUID userId, List<VaultItem> items) {
        if (items.isEmpty()) {
            return Set.of();
        }
        Set<UUID> itemIds = items.stream().map(VaultItem::getId).collect(Collectors.toSet());
        return favoriteRepository.findByUserId(userId).stream()
                .map(fav -> fav.getVaultItem().getId())
                .filter(itemIds::contains)
                .collect(Collectors.toSet());
    }

    private boolean canSeeTrashItem(VaultUserPrincipal principal, VaultItem item) {
        return principal.isOwnerOrAdmin(item.getFamilyId()) || item.getCreatedBy().equals(principal.getId());
    }

    private void requireTrashAccess(VaultUserPrincipal principal, VaultItem item) {
        permissionService.requireFamilyAccess(principal, item.getFamilyId());
        if (!canSeeTrashItem(principal, item)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this trashed item");
        }
    }

    private PasswordHealthResponse.HealthItem toHealthItem(VaultItem item) {
        String secret = encryptionService.decrypt(item.getSecretEncrypted());
        PasswordStrength strength = healthAnalyzer.analyze(secret);
        return new PasswordHealthResponse.HealthItem(
                item.getId(),
                item.getTitle(),
                item.getCategory(),
                strength,
                healthAnalyzer.recommendation(strength)
        );
    }

    private VaultItemSummaryResponse toSummary(VaultItem item, VaultUserPrincipal principal, boolean favorite) {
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
                favorite,
                item.getExpiresAt(),
                item.getRemindBeforeDays(),
                item.getUpdatedAt()
        );
    }

    private VaultItemResponse toDetail(
            VaultItem item,
            VaultUserPrincipal principal,
            boolean includeSecret,
            boolean favorite
    ) {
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
                favorite,
                item.isDeleted(),
                item.getDeletedAt(),
                item.getExpiresAt(),
                item.getRemindBeforeDays(),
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
