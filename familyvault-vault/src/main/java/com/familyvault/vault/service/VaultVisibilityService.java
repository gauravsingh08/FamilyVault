package com.familyvault.vault.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.familyvault.vault.domain.VaultGroup;
import com.familyvault.vault.domain.VaultGroupItem;
import com.familyvault.vault.repository.VaultGroupItemRepository;
import com.familyvault.vault.repository.VaultGroupRepository;
import com.familyvault.vault.repository.VaultItemRepository;
import com.familyvault.vault.repository.VaultShareRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultVisibilityService {

    private final VaultGroupItemRepository groupItemRepository;
    private final VaultGroupRepository groupRepository;
    private final VaultShareRepository vaultShareRepository;
    private final VaultItemRepository vaultItemRepository;

    public VaultVisibilityService(
            VaultGroupItemRepository groupItemRepository,
            VaultGroupRepository groupRepository,
            VaultShareRepository vaultShareRepository,
            VaultItemRepository vaultItemRepository
    ) {
        this.groupItemRepository = groupItemRepository;
        this.groupRepository = groupRepository;
        this.vaultShareRepository = vaultShareRepository;
        this.vaultItemRepository = vaultItemRepository;
    }

    @Transactional(readOnly = true)
    public Set<UUID> hiddenItemIds(VaultUserPrincipal principal, UUID familyId) {
        if (principal.isOwnerOrAdmin(familyId)) {
            return Set.of();
        }

        List<UUID> restricted = groupItemRepository.findRestrictedItemIds(familyId);
        if (restricted.isEmpty()) {
            return Set.of();
        }

        Set<UUID> visible = new HashSet<>();
        visible.addAll(groupItemRepository.findRestrictedItemIdsVisibleToUser(familyId, principal.getId()));
        visible.addAll(groupItemRepository.findRestrictedItemIdsCreatedByUser(familyId, principal.getId()));
        visible.addAll(vaultItemRepository.findIdsByFamilyIdAndCreatedBy(familyId, principal.getId()));

        Set<UUID> sharedWithUser = vaultShareRepository.findBySharedWithUserId(principal.getId()).stream()
                .map(share -> share.getVaultItem().getId())
                .collect(Collectors.toSet());
        visible.addAll(sharedWithUser);

        return restricted.stream()
                .filter(id -> !visible.contains(id))
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public boolean isRestricted(UUID itemId) {
        List<VaultGroupItem> memberships = groupItemRepository.findByVaultItemId(itemId);
        if (memberships.isEmpty()) {
            return false;
        }
        Set<UUID> groupIds = memberships.stream().map(VaultGroupItem::getGroupId).collect(Collectors.toSet());
        return groupRepository.findAllById(groupIds).stream().anyMatch(VaultGroup::isRestricted);
    }
}
