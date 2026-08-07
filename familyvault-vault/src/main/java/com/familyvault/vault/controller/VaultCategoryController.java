package com.familyvault.vault.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.familyvault.vault.dto.CategoryResponse;
import com.familyvault.vault.dto.CreateCategoryRequest;
import com.familyvault.vault.security.VaultUserPrincipal;
import com.familyvault.vault.service.VaultCategoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/vault/categories")
@Tag(name = "Vault Categories")
@SecurityRequirement(name = "bearerAuth")
public class VaultCategoryController {

    private final VaultCategoryService categoryService;

    public VaultCategoryController(VaultCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List system and family categories")
    public List<CategoryResponse> list(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @RequestParam UUID familyId
    ) {
        return categoryService.list(principal, familyId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a custom family category")
    public CategoryResponse create(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @Valid @RequestBody CreateCategoryRequest request
    ) {
        return categoryService.create(principal, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a custom family category")
    public void delete(
            @AuthenticationPrincipal VaultUserPrincipal principal,
            @PathVariable UUID id
    ) {
        categoryService.delete(principal, id);
    }
}
