package com.familyvault.vault.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.vault.domain.AuditAction;
import com.familyvault.vault.domain.SharePermission;
import com.familyvault.vault.domain.VaultGroup;
import com.familyvault.vault.domain.VaultGroupItem;
import com.familyvault.vault.domain.VaultGroupMember;
import com.familyvault.vault.domain.VaultItem;
import com.familyvault.vault.dto.AssignGroupMemberRequest;
import com.familyvault.vault.dto.CreateVaultGroupRequest;
import com.familyvault.vault.dto.UpdateVaultGroupRequest;
import com.familyvault.vault.dto.VaultGroupMemberResponse;
import com.familyvault.vault.dto.VaultGroupResponse;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.VaultGroupItemRepository;
import com.familyvault.vault.repository.VaultGroupMemberRepository;
import com.familyvault.vault.repository.VaultGroupRepository;
import com.familyvault.vault.repository.VaultItemRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultGroupService {

    private final VaultGroupRepository groupRepository;
    private final VaultGroupItemRepository groupItemRepository;
    private final VaultGroupMemberRepository groupMemberRepository;
    private final VaultItemRepository vaultItemRepository;
    private final VaultPermissionService permissionService;
    private final VaultVisibilityService visibilityService;
    private final AuditService auditService;

    public VaultGroupService(
            VaultGroupRepository groupRepository,
            VaultGroupItemRepository groupItemRepository,
            VaultGroupMemberRepository groupMemberRepository,
            VaultItemRepository vaultItemRepository,
            VaultPermissionService permissionService,
            VaultVisibilityService visibilityService,
            AuditService auditService
    ) {
        this.groupRepository = groupRepository;
        this.groupItemRepository = groupItemRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.vaultItemRepository = vaultItemRepository;
        this.permissionService = permissionService;
        this.visibilityService = visibilityService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<VaultGroupResponse> list(VaultUserPrincipal principal, UUID familyId) {
        permissionService.requireFamilyAccess(principal, familyId);
        List<VaultGroup> groups = groupRepository.findByFamilyIdOrderByNameAsc(familyId);
        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, familyId);
        return groups.stream()
                .filter(group -> canSeeGroup(principal, group, hidden))
                .map(group -> toResponse(group, hidden))
                .toList();
    }

    @Transactional(readOnly = true)
    public VaultGroupResponse get(VaultUserPrincipal principal, UUID groupId) {
        VaultGroup group = getGroup(groupId);
        permissionService.requireFamilyAccess(principal, group.getFamilyId());
        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, group.getFamilyId());
        if (!canSeeGroup(principal, group, hidden)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this group");
        }
        return toResponse(group, hidden);
    }

    @Transactional
    public VaultGroupResponse create(VaultUserPrincipal principal, CreateVaultGroupRequest request) {
        permissionService.requireManageGroups(principal, request.familyId());
        VaultGroup group = VaultGroup.builder()
                .familyId(request.familyId())
                .name(request.name().trim())
                .description(trimToNull(request.description()))
                .color(trimToNull(request.color()))
                .icon(trimToNull(request.icon()))
                .restricted(Boolean.TRUE.equals(request.restricted()))
                .createdBy(principal.getId())
                .build();
        groupRepository.save(group);
        auditService.record(
                group.getFamilyId(),
                null,
                principal.getId(),
                AuditAction.GROUP_CREATE,
                group.getName()
        );
        return toResponse(group, Set.of());
    }

    @Transactional
    public VaultGroupResponse update(VaultUserPrincipal principal, UUID groupId, UpdateVaultGroupRequest request) {
        VaultGroup group = getGroup(groupId);
        requireCanManageGroup(principal, group);
        group.setName(request.name().trim());
        group.setDescription(trimToNull(request.description()));
        group.setColor(trimToNull(request.color()));
        group.setIcon(trimToNull(request.icon()));
        if (request.restricted() != null) {
            group.setRestricted(request.restricted());
        }
        groupRepository.save(group);
        auditService.record(
                group.getFamilyId(),
                null,
                principal.getId(),
                AuditAction.GROUP_UPDATE,
                group.getName()
        );
        return toResponse(group, visibilityService.hiddenItemIds(principal, group.getFamilyId()));
    }

    @Transactional
    public void delete(VaultUserPrincipal principal, UUID groupId) {
        VaultGroup group = getGroup(groupId);
        requireCanManageGroup(principal, group);
        auditService.record(
                group.getFamilyId(),
                null,
                principal.getId(),
                AuditAction.GROUP_DELETE,
                group.getName()
        );
        groupRepository.delete(group);
    }

    @Transactional(readOnly = true)
    public List<UUID> listItemIds(VaultUserPrincipal principal, UUID groupId) {
        VaultGroup group = getGroup(groupId);
        permissionService.requireFamilyAccess(principal, group.getFamilyId());
        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, group.getFamilyId());
        if (!canSeeGroup(principal, group, hidden)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this group");
        }
        return groupItemRepository.findItemIdsByGroupId(groupId).stream()
                .filter(id -> !hidden.contains(id))
                .toList();
    }

    @Transactional
    public void addItem(VaultUserPrincipal principal, UUID groupId, UUID itemId) {
        VaultGroup group = getGroup(groupId);
        requireCanManageGroup(principal, group);
        VaultItem item = vaultItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vault item not found"));
        if (item.isDeleted()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot add a trashed credential to a group");
        }
        if (!item.getFamilyId().equals(group.getFamilyId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Credential belongs to a different family");
        }
        permissionService.requireView(principal, item);
        if (!groupItemRepository.existsByGroupIdAndVaultItemId(groupId, itemId)) {
            groupItemRepository.save(VaultGroupItem.builder()
                    .groupId(groupId)
                    .vaultItemId(itemId)
                    .addedBy(principal.getId())
                    .build());
            auditService.record(
                    group.getFamilyId(),
                    itemId,
                    principal.getId(),
                    AuditAction.GROUP_ITEM_ADD,
                    "group=" + group.getName() + ", item=" + item.getTitle()
            );
        }
    }

    @Transactional
    public void removeItem(VaultUserPrincipal principal, UUID groupId, UUID itemId) {
        VaultGroup group = getGroup(groupId);
        requireCanManageGroup(principal, group);
        if (groupItemRepository.existsByGroupIdAndVaultItemId(groupId, itemId)) {
            groupItemRepository.deleteByGroupIdAndVaultItemId(groupId, itemId);
            auditService.record(
                    group.getFamilyId(),
                    itemId,
                    principal.getId(),
                    AuditAction.GROUP_ITEM_REMOVE,
                    "group=" + group.getName()
            );
        }
    }

    @Transactional(readOnly = true)
    public List<VaultGroupMemberResponse> listMembers(VaultUserPrincipal principal, UUID groupId) {
        VaultGroup group = getGroup(groupId);
        permissionService.requireFamilyAccess(principal, group.getFamilyId());
        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, group.getFamilyId());
        if (!canSeeGroup(principal, group, hidden)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot view this group");
        }
        return groupMemberRepository.findByGroupId(groupId).stream()
                .map(this::toMemberResponse)
                .toList();
    }

    @Transactional
    public VaultGroupMemberResponse assignMember(
            VaultUserPrincipal principal,
            UUID groupId,
            AssignGroupMemberRequest request
    ) {
        VaultGroup group = getGroup(groupId);
        requireCanManageGroup(principal, group);
        if (!principal.belongsToFamily(group.getFamilyId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not a member of this family");
        }
        VaultGroupMember member = groupMemberRepository.findByGroupIdAndUserId(groupId, request.userId())
                .orElseGet(() -> VaultGroupMember.builder()
                        .groupId(groupId)
                        .userId(request.userId())
                        .build());
        member.setPermission(request.permission());
        member.setAssignedBy(principal.getId());
        groupMemberRepository.save(member);
        auditService.record(
                group.getFamilyId(),
                null,
                principal.getId(),
                AuditAction.GROUP_ASSIGN,
                "group=" + group.getName() + ", user=" + request.userId() + ", permission=" + request.permission()
        );
        return toMemberResponse(member);
    }

    @Transactional
    public void unassignMember(VaultUserPrincipal principal, UUID groupId, UUID userId) {
        VaultGroup group = getGroup(groupId);
        requireCanManageGroup(principal, group);
        groupMemberRepository.deleteByGroupIdAndUserId(groupId, userId);
        auditService.record(
                group.getFamilyId(),
                null,
                principal.getId(),
                AuditAction.GROUP_UNASSIGN,
                "group=" + group.getName() + ", user=" + userId
        );
    }

    @Transactional(readOnly = true)
    public List<VaultGroupResponse> listForItem(VaultUserPrincipal principal, UUID itemId) {
        VaultItem item = vaultItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vault item not found"));
        permissionService.requireView(principal, item);
        List<VaultGroupItem> memberships = groupItemRepository.findByVaultItemId(itemId);
        if (memberships.isEmpty()) {
            return List.of();
        }
        Set<UUID> hidden = visibilityService.hiddenItemIds(principal, item.getFamilyId());
        Map<UUID, VaultGroup> groups = new HashMap<>();
        groupRepository.findAllById(memberships.stream().map(VaultGroupItem::getGroupId).toList())
                .forEach(g -> groups.put(g.getId(), g));
        List<VaultGroupResponse> result = new ArrayList<>();
        for (VaultGroupItem membership : memberships) {
            VaultGroup group = groups.get(membership.getGroupId());
            if (group != null && canSeeGroup(principal, group, hidden)) {
                result.add(toResponse(group, hidden));
            }
        }
        return result;
    }

    private boolean canSeeGroup(VaultUserPrincipal principal, VaultGroup group, Set<UUID> hidden) {
        if (!group.isRestricted()) {
            return true;
        }
        if (principal.isOwnerOrAdmin(group.getFamilyId())) {
            return true;
        }
        if (group.getCreatedBy().equals(principal.getId())) {
            return true;
        }
        if (groupMemberRepository.findByGroupIdAndUserId(group.getId(), principal.getId()).isPresent()) {
            return true;
        }
        // Visible if any of its visible credentials are accessible to the user
        List<UUID> itemIds = groupItemRepository.findItemIdsByGroupId(group.getId());
        return itemIds.stream().anyMatch(id -> !hidden.contains(id));
    }

    private void requireCanManageGroup(VaultUserPrincipal principal, VaultGroup group) {
        permissionService.requireManageGroups(principal, group.getFamilyId());
        if (principal.isOwnerOrAdmin(group.getFamilyId()) || group.getCreatedBy().equals(principal.getId())) {
            return;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "You cannot manage this group");
    }

    private VaultGroup getGroup(UUID groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Group not found"));
    }

    private VaultGroupResponse toResponse(VaultGroup group, Set<UUID> hidden) {
        List<UUID> memberIds = groupMemberRepository.findByGroupId(group.getId()).stream()
                .map(VaultGroupMember::getUserId)
                .toList();
        int itemCount = (int) groupItemRepository.findItemIdsByGroupId(group.getId()).stream()
                .filter(id -> !hidden.contains(id))
                .count();
        return new VaultGroupResponse(
                group.getId(),
                group.getFamilyId(),
                group.getName(),
                group.getDescription(),
                group.getColor(),
                group.getIcon(),
                group.isRestricted(),
                group.getCreatedBy(),
                itemCount,
                memberIds,
                group.getCreatedAt(),
                group.getUpdatedAt()
        );
    }

    private VaultGroupMemberResponse toMemberResponse(VaultGroupMember member) {
        return new VaultGroupMemberResponse(
                member.getGroupId(),
                member.getUserId(),
                member.getPermission(),
                member.getAssignedBy(),
                member.getAssignedAt()
        );
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
