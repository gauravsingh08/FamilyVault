package com.familyvault.vault.security;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class VaultUserPrincipal implements UserDetails {

    private final UUID id;
    private final String email;
    private final List<UUID> familyIds;
    private final Map<UUID, String> familyRoles;
    private final List<GrantedAuthority> authorities;

    public VaultUserPrincipal(
            UUID id,
            String email,
            List<UUID> familyIds,
            Map<UUID, String> familyRoles
    ) {
        this.id = id;
        this.email = email;
        this.familyIds = familyIds;
        this.familyRoles = familyRoles;
        this.authorities = familyRoles.values().stream()
                .distinct()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .map(GrantedAuthority.class::cast)
                .toList();
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public List<UUID> getFamilyIds() {
        return familyIds;
    }

    public Map<UUID, String> getFamilyRoles() {
        return familyRoles;
    }

    public String roleInFamily(UUID familyId) {
        return familyRoles.get(familyId);
    }

    public boolean belongsToFamily(UUID familyId) {
        return familyIds.contains(familyId);
    }

    public boolean isOwnerOrAdmin(UUID familyId) {
        String role = roleInFamily(familyId);
        return "OWNER".equals(role) || "ADMIN".equals(role);
    }

    public boolean isViewer(UUID familyId) {
        return "VIEWER".equals(roleInFamily(familyId));
    }

    public boolean canCreateCredentials(UUID familyId) {
        String role = roleInFamily(familyId);
        return "OWNER".equals(role) || "ADMIN".equals(role) || "MEMBER".equals(role);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
