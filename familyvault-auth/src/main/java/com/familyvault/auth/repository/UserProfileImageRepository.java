package com.familyvault.auth.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.familyvault.auth.domain.UserProfileImage;

public interface UserProfileImageRepository extends JpaRepository<UserProfileImage, UUID> {
}
