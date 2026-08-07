package com.familyvault.auth.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.auth.domain.Family;

public interface FamilyRepository extends JpaRepository<Family, UUID> {
}
