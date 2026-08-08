package com.familyvault.auth.service;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.familyvault.auth.config.S3Properties;
import com.familyvault.auth.exception.ApiException;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

@Service
public class S3StorageService {

    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    private final S3Properties properties;
    private final ObjectProvider<S3Client> s3ClientProvider;
    private final ObjectProvider<S3Presigner> s3PresignerProvider;

    public S3StorageService(
            S3Properties properties,
            ObjectProvider<S3Client> s3ClientProvider,
            ObjectProvider<S3Presigner> s3PresignerProvider
    ) {
        this.properties = properties;
        this.s3ClientProvider = s3ClientProvider;
        this.s3PresignerProvider = s3PresignerProvider;
    }

    public void requireConfigured() {
        if (!properties.isConfigured()) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Profile image storage is not configured. Set AWS_S3_BUCKET to enable S3 uploads."
            );
        }
        if (s3ClientProvider.getIfAvailable() == null || s3PresignerProvider.getIfAvailable() == null) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Profile image storage is not configured. AWS S3 client is unavailable."
            );
        }
    }

    public void putObject(String objectKey, String contentType, long contentLength, InputStream inputStream) {
        requireConfigured();
        try {
            s3ClientProvider.getObject().putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(objectKey)
                            .contentType(contentType)
                            .contentLength(contentLength)
                            .build(),
                    RequestBody.fromInputStream(inputStream, contentLength)
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to upload object to S3 key={}", objectKey, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to upload profile image to storage");
        }
    }

    public void deleteObject(String objectKey) {
        requireConfigured();
        try {
            s3ClientProvider.getObject().deleteObject(
                    DeleteObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(objectKey)
                            .build()
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to delete S3 object key={}", objectKey, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to delete profile image from storage");
        }
    }

    public PresignedUrl createPresignedGetUrl(String objectKey) {
        requireConfigured();
        try {
            Duration ttl = Duration.ofSeconds(Math.max(30, properties.presignTtlSeconds()));
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(properties.bucket())
                    .key(objectKey)
                    .build();
            PresignedGetObjectRequest presigned = s3PresignerProvider.getObject().presignGetObject(
                    GetObjectPresignRequest.builder()
                            .signatureDuration(ttl)
                            .getObjectRequest(getObjectRequest)
                            .build()
            );
            return new PresignedUrl(presigned.url().toString(), Instant.now().plus(ttl));
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Failed to create presigned URL for key={}", objectKey, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to create profile image download URL");
        }
    }

    public Optional<String> bucket() {
        return properties.isConfigured() ? Optional.of(properties.bucket()) : Optional.empty();
    }

    public record PresignedUrl(String url, Instant expiresAt) {
    }
}
