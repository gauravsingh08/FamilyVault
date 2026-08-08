package com.familyvault.auth.service;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.familyvault.auth.config.S3Properties;
import com.familyvault.auth.domain.AuthAuditAction;
import com.familyvault.auth.domain.UserProfileImage;
import com.familyvault.auth.dto.ProfileImageResponse;
import com.familyvault.auth.dto.ProfileImageUrlResponse;
import com.familyvault.auth.exception.ApiException;
import com.familyvault.auth.repository.UserProfileImageRepository;
import com.familyvault.auth.repository.UserRepository;
import com.familyvault.auth.security.UserPrincipal;

@Service
public class ProfileImageService {

    private static final Set<String> DEFAULT_ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    private final UserRepository userRepository;
    private final UserProfileImageRepository profileImageRepository;
    private final S3StorageService s3StorageService;
    private final S3Properties s3Properties;
    private final AuthAuditService authAuditService;

    public ProfileImageService(
            UserRepository userRepository,
            UserProfileImageRepository profileImageRepository,
            S3StorageService s3StorageService,
            S3Properties s3Properties,
            AuthAuditService authAuditService
    ) {
        this.userRepository = userRepository;
        this.profileImageRepository = profileImageRepository;
        this.s3StorageService = s3StorageService;
        this.s3Properties = s3Properties;
        this.authAuditService = authAuditService;
    }

    @Transactional(readOnly = true)
    public boolean hasProfileImage(UUID userId) {
        return profileImageRepository.existsById(userId);
    }

    @Transactional
    public ProfileImageResponse upload(UserPrincipal principal, MultipartFile file) {
        s3StorageService.requireConfigured();
        UUID userId = principal.getId();
        ensureUserExists(userId);
        validateFile(file);

        String originalName = StringUtils.cleanPath(file.getOriginalFilename() == null ? "profile" : file.getOriginalFilename());
        originalName = sanitizeFileName(originalName);
        String contentType = normalizeContentType(file.getContentType());
        long size = file.getSize();
        String objectKey = buildObjectKey(userId, originalName);

        UserProfileImage existing = profileImageRepository.findById(userId).orElse(null);
        String previousKey = existing == null ? null : existing.getObjectKey();

        try {
            s3StorageService.putObject(objectKey, contentType, size, file.getInputStream());
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unable to read uploaded file");
        }

        boolean replaced = existing != null;
        UserProfileImage image = existing == null
                ? UserProfileImage.builder().userId(userId).build()
                : existing;
        image.setObjectKey(objectKey);
        image.setOriginalFileName(originalName);
        image.setContentType(contentType);
        image.setFileSize(size);
        image.setUploadedAt(java.time.Instant.now());
        profileImageRepository.save(image);

        if (previousKey != null && !previousKey.equals(objectKey)) {
            try {
                s3StorageService.deleteObject(previousKey);
            } catch (ApiException ignored) {
                // Replacement already saved; orphan cleanup can be retried later.
            }
        }

        authAuditService.record(
                null,
                userId,
                replaced ? AuthAuditAction.PROFILE_IMAGE_REPLACED : AuthAuditAction.PROFILE_IMAGE_UPLOADED,
                "objectKey=" + objectKey + ", contentType=" + contentType + ", fileSize=" + size
        );

        return new ProfileImageResponse(
                image.getObjectKey(),
                image.getOriginalFileName(),
                image.getContentType(),
                image.getFileSize(),
                image.getUploadedAt(),
                replaced
        );
    }

    @Transactional(readOnly = true)
    public ProfileImageUrlResponse getUrl(UserPrincipal principal) {
        UserProfileImage image = profileImageRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Profile image not found"));
        S3StorageService.PresignedUrl presigned = s3StorageService.createPresignedGetUrl(image.getObjectKey());
        return new ProfileImageUrlResponse(presigned.url(), presigned.expiresAt());
    }

    @Transactional
    public void delete(UserPrincipal principal) {
        UUID userId = principal.getId();
        UserProfileImage image = profileImageRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Profile image not found"));
        String objectKey = image.getObjectKey();
        s3StorageService.deleteObject(objectKey);
        profileImageRepository.delete(image);
        authAuditService.record(
                null,
                userId,
                AuthAuditAction.PROFILE_IMAGE_DELETED,
                "objectKey=" + objectKey
        );
    }

    private void ensureUserExists(UUID userId) {
        if (!userRepository.existsById(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "User not found");
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Profile image file is required");
        }
        Set<String> allowed = s3Properties.allowedContentTypes() == null || s3Properties.allowedContentTypes().isEmpty()
                ? DEFAULT_ALLOWED_TYPES
                : s3Properties.allowedContentTypes();
        String contentType = normalizeContentType(file.getContentType());
        if (!allowed.contains(contentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported image type. Allowed: JPEG, PNG, WebP");
        }
        if (file.getSize() > s3Properties.maxFileSizeBytes()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Image exceeds maximum size of " + s3Properties.maxFileSizeBytes() + " bytes"
            );
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        if (name.endsWith(".exe") || name.endsWith(".sh") || name.endsWith(".bat") || name.endsWith(".cmd")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Executable files are not allowed");
        }
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "";
        }
        return contentType.trim().toLowerCase(Locale.ROOT).split(";")[0].trim();
    }

    private String sanitizeFileName(String originalName) {
        String name = originalName.replace("\\", "/");
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (name.isBlank()) {
            name = "profile.jpg";
        }
        if (name.length() > 100) {
            name = name.substring(name.length() - 100);
        }
        return name;
    }

    private String buildObjectKey(UUID userId, String originalName) {
        String prefix = s3Properties.profilePrefix() == null || s3Properties.profilePrefix().isBlank()
                ? "profiles"
                : s3Properties.profilePrefix().replaceAll("^/+|/+$", "");
        return prefix + "/" + userId + "/" + UUID.randomUUID() + "-" + originalName;
    }
}
