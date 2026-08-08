package com.familyvault.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import com.familyvault.auth.config.S3Properties;
import com.familyvault.auth.domain.AuthAuditAction;
import com.familyvault.auth.domain.UserProfileImage;
import com.familyvault.auth.dto.ProfileImageResponse;
import com.familyvault.auth.dto.ProfileImageUrlResponse;
import com.familyvault.auth.exception.ApiException;
import com.familyvault.auth.repository.UserProfileImageRepository;
import com.familyvault.auth.repository.UserRepository;
import com.familyvault.auth.security.UserPrincipal;

@ExtendWith(MockitoExtension.class)
class ProfileImageServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileImageRepository profileImageRepository;
    @Mock
    private S3StorageService s3StorageService;
    @Mock
    private AuthAuditService authAuditService;

    private S3Properties properties;
    private ProfileImageService service;
    private UserPrincipal principal;
    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        principal = UserPrincipal.from(
                com.familyvault.auth.domain.User.builder()
                        .id(userId)
                        .email("a@example.com")
                        .passwordHash("x")
                        .firstName("A")
                        .lastName("B")
                        .enabled(true)
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build(),
                java.util.List.of()
        );
        properties = new S3Properties(
                "ap-south-1",
                "familyvault-prod-files",
                "profiles",
                5_242_880L,
                900L,
                Set.of("image/jpeg", "image/png", "image/webp")
        );
        service = new ProfileImageService(
                userRepository,
                profileImageRepository,
                s3StorageService,
                properties,
                authAuditService
        );
    }

    @Test
    void uploadValidJpeg() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(profileImageRepository.findById(userId)).thenReturn(Optional.empty());
        when(profileImageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(s3StorageService).requireConfigured();
        doNothing().when(s3StorageService).putObject(anyString(), anyString(), anyLong(), any());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.jpg",
                "image/jpeg",
                "fake-image".getBytes(StandardCharsets.UTF_8)
        );

        ProfileImageResponse response = service.upload(principal, file);

        assertEquals("image/jpeg", response.contentType());
        assertEquals("avatar.jpg", response.originalFileName());
        assertTrue(response.objectKey().startsWith("profiles/" + userId + "/"));
        assertTrue(response.objectKey().endsWith("-avatar.jpg"));
        verify(authAuditService).record(eq(null), eq(userId), eq(AuthAuditAction.PROFILE_IMAGE_UPLOADED), anyString());
    }

    @Test
    void rejectInvalidContentType() {
        doNothing().when(s3StorageService).requireConfigured();
        when(userRepository.existsById(userId)).thenReturn(true);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "malware.exe",
                "application/octet-stream",
                "x".getBytes(StandardCharsets.UTF_8)
        );
        ApiException ex = assertThrows(ApiException.class, () -> service.upload(principal, file));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(s3StorageService, never()).putObject(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void rejectOversizedFile() {
        doNothing().when(s3StorageService).requireConfigured();
        when(userRepository.existsById(userId)).thenReturn(true);
        byte[] big = new byte[(int) properties.maxFileSizeBytes() + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", big);
        ApiException ex = assertThrows(ApiException.class, () -> service.upload(principal, file));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void replaceDeletesPreviousObject() {
        when(userRepository.existsById(userId)).thenReturn(true);
        UserProfileImage existing = UserProfileImage.builder()
                .userId(userId)
                .objectKey("profiles/" + userId + "/old-avatar.jpg")
                .originalFileName("old-avatar.jpg")
                .contentType("image/jpeg")
                .fileSize(10)
                .uploadedAt(Instant.now())
                .build();
        when(profileImageRepository.findById(userId)).thenReturn(Optional.of(existing));
        when(profileImageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(s3StorageService).requireConfigured();
        doNothing().when(s3StorageService).putObject(anyString(), anyString(), anyLong(), any());
        doNothing().when(s3StorageService).deleteObject(anyString());

        MockMultipartFile file = new MockMultipartFile("file", "new.png", "image/png", "img".getBytes());
        ProfileImageResponse response = service.upload(principal, file);

        assertTrue(response.replaced());
        verify(s3StorageService).deleteObject("profiles/" + userId + "/old-avatar.jpg");
        verify(authAuditService).record(eq(null), eq(userId), eq(AuthAuditAction.PROFILE_IMAGE_REPLACED), anyString());
    }

    @Test
    void deleteRemovesObjectAndRow() {
        UserProfileImage existing = UserProfileImage.builder()
                .userId(userId)
                .objectKey("profiles/" + userId + "/avatar.jpg")
                .originalFileName("avatar.jpg")
                .contentType("image/jpeg")
                .fileSize(10)
                .uploadedAt(Instant.now())
                .build();
        when(profileImageRepository.findById(userId)).thenReturn(Optional.of(existing));
        doNothing().when(s3StorageService).deleteObject(anyString());

        service.delete(principal);

        verify(profileImageRepository).delete(existing);
        verify(authAuditService).record(eq(null), eq(userId), eq(AuthAuditAction.PROFILE_IMAGE_DELETED), anyString());
    }

    @Test
    void getUrlRequiresExistingImage() {
        when(profileImageRepository.findById(userId)).thenReturn(Optional.empty());
        ApiException ex = assertThrows(ApiException.class, () -> service.getUrl(principal));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void getUrlReturnsPresigned() {
        UserProfileImage existing = UserProfileImage.builder()
                .userId(userId)
                .objectKey("profiles/" + userId + "/avatar.jpg")
                .originalFileName("avatar.jpg")
                .contentType("image/jpeg")
                .fileSize(10)
                .uploadedAt(Instant.now())
                .build();
        when(profileImageRepository.findById(userId)).thenReturn(Optional.of(existing));
        Instant expires = Instant.now().plusSeconds(900);
        when(s3StorageService.createPresignedGetUrl(existing.getObjectKey()))
                .thenReturn(new S3StorageService.PresignedUrl("https://example.com/signed", expires));

        ProfileImageUrlResponse response = service.getUrl(principal);
        assertEquals("https://example.com/signed", response.url());
        assertEquals(expires, response.expiresAt());
    }

    @Test
    void uploadRequiresConfiguredS3() {
        org.mockito.Mockito.doThrow(new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "not configured"))
                .when(s3StorageService).requireConfigured();
        MockMultipartFile file = new MockMultipartFile("file", "a.jpg", "image/jpeg", "x".getBytes());
        ApiException ex = assertThrows(ApiException.class, () -> service.upload(principal, file));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    @Test
    void objectKeyUsesPrefixAndUuid() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(profileImageRepository.findById(userId)).thenReturn(Optional.empty());
        ArgumentCaptor<UserProfileImage> captor = ArgumentCaptor.forClass(UserProfileImage.class);
        when(profileImageRepository.save(captor.capture())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(s3StorageService).requireConfigured();
        doNothing().when(s3StorageService).putObject(anyString(), anyString(), anyLong(), any());

        MockMultipartFile file = new MockMultipartFile("file", "pic.webp", "image/webp", "x".getBytes());
        service.upload(principal, file);

        String key = captor.getValue().getObjectKey();
        assertTrue(key.matches("profiles/" + userId + "/[0-9a-f\\-]+-pic\\.webp"));
    }
}
