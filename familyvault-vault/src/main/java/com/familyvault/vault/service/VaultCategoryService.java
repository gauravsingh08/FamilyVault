package com.familyvault.vault.service;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.familyvault.vault.domain.VaultCategoryDef;
import com.familyvault.vault.dto.CategoryResponse;
import com.familyvault.vault.dto.CreateCategoryRequest;
import com.familyvault.vault.exception.ApiException;
import com.familyvault.vault.repository.VaultCategoryRepository;
import com.familyvault.vault.repository.VaultItemRepository;
import com.familyvault.vault.security.VaultUserPrincipal;

@Service
public class VaultCategoryService {

    private static final Pattern CODE_SANITIZE = Pattern.compile("[^A-Z0-9]+");

    private final VaultCategoryRepository categoryRepository;
    private final VaultItemRepository vaultItemRepository;
    private final VaultPermissionService permissionService;

    public VaultCategoryService(
            VaultCategoryRepository categoryRepository,
            VaultItemRepository vaultItemRepository,
            VaultPermissionService permissionService
    ) {
        this.categoryRepository = categoryRepository;
        this.vaultItemRepository = vaultItemRepository;
        this.permissionService = permissionService;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(VaultUserPrincipal principal, UUID familyId) {
        permissionService.requireFamilyAccess(principal, familyId);
        return categoryRepository.findAvailableForFamily(familyId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public CategoryResponse create(VaultUserPrincipal principal, CreateCategoryRequest request) {
        permissionService.requireCanCreate(principal, request.familyId());
        String label = request.label().trim();
        if (!StringUtils.hasText(label)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Category label is required");
        }
        String code = toCode(label);
        if (!StringUtils.hasText(code)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Category label must contain letters or numbers");
        }
        if (code.length() > 50) {
            code = code.substring(0, 50);
        }
        List<VaultCategoryDef> existing = categoryRepository.findByCodeForFamily(request.familyId(), code);
        if (!existing.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "A category with this name already exists");
        }
        if (categoryRepository.existsByFamilyIdAndCodeIgnoreCase(request.familyId(), code)) {
            throw new ApiException(HttpStatus.CONFLICT, "A category with this name already exists");
        }

        VaultCategoryDef category = VaultCategoryDef.builder()
                .familyId(request.familyId())
                .code(code)
                .label(label)
                .icon("custom")
                .system(false)
                .createdBy(principal.getId())
                .build();
        categoryRepository.save(category);
        return toResponse(category);
    }

    @Transactional
    public void delete(VaultUserPrincipal principal, UUID id) {
        VaultCategoryDef category = categoryRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Category not found"));
        if (category.isSystem() || category.getFamilyId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Built-in categories cannot be deleted");
        }
        permissionService.requireCanCreate(principal, category.getFamilyId());
        if (vaultItemRepository.existsByFamilyIdAndCategoryAndDeletedFalse(category.getFamilyId(), category.getCode())) {
            throw new ApiException(HttpStatus.CONFLICT, "Category is in use by credentials and cannot be deleted");
        }
        categoryRepository.delete(category);
    }

    @Transactional(readOnly = true)
    public void requireValidCategory(UUID familyId, String categoryCode) {
        if (!StringUtils.hasText(categoryCode)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Category is required");
        }
        String code = categoryCode.trim().toUpperCase(Locale.ROOT);
        List<VaultCategoryDef> matches = categoryRepository.findByCodeForFamily(familyId, code);
        if (matches.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unknown category: " + categoryCode);
        }
    }

    public String normalizeCode(String categoryCode) {
        return categoryCode.trim().toUpperCase(Locale.ROOT);
    }

    private String toCode(String label) {
        String upper = label.trim().toUpperCase(Locale.ROOT);
        String sanitized = CODE_SANITIZE.matcher(upper).replaceAll("_");
        while (sanitized.startsWith("_")) {
            sanitized = sanitized.substring(1);
        }
        while (sanitized.endsWith("_")) {
            sanitized = sanitized.substring(0, sanitized.length() - 1);
        }
        return sanitized.replaceAll("_+", "_");
    }

    private CategoryResponse toResponse(VaultCategoryDef category) {
        return new CategoryResponse(
                category.getId(),
                category.getFamilyId(),
                category.getCode(),
                category.getLabel(),
                category.getIcon(),
                category.isSystem(),
                category.getCreatedAt()
        );
    }
}
