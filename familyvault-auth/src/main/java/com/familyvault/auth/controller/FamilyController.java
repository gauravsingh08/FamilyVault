package com.familyvault.auth.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.familyvault.auth.dto.CreateFamilyRequest;
import com.familyvault.auth.dto.FamilyResponse;
import com.familyvault.auth.security.UserPrincipal;
import com.familyvault.auth.service.FamilyService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/families")
@Tag(name = "Families")
@SecurityRequirement(name = "bearerAuth")
public class FamilyController {

    private final FamilyService familyService;

    public FamilyController(FamilyService familyService) {
        this.familyService = familyService;
    }

    @GetMapping
    @Operation(summary = "List families for current user")
    public List<FamilyResponse> listMyFamilies(@AuthenticationPrincipal UserPrincipal principal) {
        return familyService.listMyFamilies(principal);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new family (caller becomes OWNER)")
    public FamilyResponse createFamily(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateFamilyRequest request
    ) {
        return familyService.createFamily(principal, request);
    }
}
