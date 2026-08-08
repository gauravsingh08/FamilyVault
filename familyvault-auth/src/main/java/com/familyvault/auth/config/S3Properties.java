package com.familyvault.auth.config;

import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "familyvault.s3")
public record S3Properties(
        String region,
        String bucket,
        String profilePrefix,
        long maxFileSizeBytes,
        long presignTtlSeconds,
        Set<String> allowedContentTypes
) {
    public boolean isConfigured() {
        return bucket != null && !bucket.isBlank();
    }
}
