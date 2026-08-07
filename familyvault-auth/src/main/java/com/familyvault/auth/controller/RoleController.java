package com.familyvault.auth.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.familyvault.auth.domain.Role;
import com.familyvault.auth.service.RoleService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/auth/roles")
@Tag(name = "Roles")
@SecurityRequirement(name = "bearerAuth")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    @Operation(summary = "List available family roles")
    public List<Map<String, Object>> listRoles() {
        return roleService.listRoles().stream()
                .map(this::toResponse)
                .toList();
    }

    private Map<String, Object> toResponse(Role role) {
        return Map.of(
                "id", role.getId(),
                "name", role.getName().name(),
                "description", role.getDescription() == null ? "" : role.getDescription()
        );
    }
}
