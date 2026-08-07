package com.familyvault.vault.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "vault_categories")
public class VaultCategoryDef {

    @Id
    private UUID id;

    @Column(name = "family_id")
    private UUID familyId;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 80)
    private String label;

    @Column(length = 40)
    private String icon;

    @Column(name = "system", nullable = false)
    private boolean system;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (id == null) {
            id = UUID.randomUUID();
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
