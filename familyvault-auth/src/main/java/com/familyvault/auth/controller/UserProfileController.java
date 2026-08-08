package com.familyvault.auth.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.familyvault.auth.dto.ProfileImageResponse;
import com.familyvault.auth.dto.ProfileImageUrlResponse;
import com.familyvault.auth.security.UserPrincipal;
import com.familyvault.auth.service.ProfileImageService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/users/me/profile-image")
@Tag(name = "User Profile")
@SecurityRequirement(name = "bearerAuth")
public class UserProfileController {

    private final ProfileImageService profileImageService;

    public UserProfileController(ProfileImageService profileImageService) {
        this.profileImageService = profileImageService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload or replace the current user's profile image")
    public ProfileImageResponse upload(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestPart("file") MultipartFile file
    ) {
        return profileImageService.upload(principal, file);
    }

    @GetMapping
    @Operation(summary = "Get a short-lived pre-signed URL for the current user's profile image")
    public ProfileImageUrlResponse getUrl(@AuthenticationPrincipal UserPrincipal principal) {
        return profileImageService.getUrl(principal);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete the current user's profile image")
    public void delete(@AuthenticationPrincipal UserPrincipal principal) {
        profileImageService.delete(principal);
    }
}
