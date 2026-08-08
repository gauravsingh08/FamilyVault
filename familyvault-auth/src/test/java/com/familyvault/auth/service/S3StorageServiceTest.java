package com.familyvault.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;

import com.familyvault.auth.config.S3Properties;
import com.familyvault.auth.exception.ApiException;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@ExtendWith(MockitoExtension.class)
class S3StorageServiceTest {

    @Mock
    private ObjectProvider<S3Client> s3ClientProvider;
    @Mock
    private ObjectProvider<S3Presigner> s3PresignerProvider;

    @Test
    void requireConfiguredFailsWhenBucketBlank() {
        S3Properties properties = new S3Properties("ap-south-1", "", "profiles", 1000, 60, java.util.Set.of());
        S3StorageService service = new S3StorageService(properties, s3ClientProvider, s3PresignerProvider);
        ApiException ex = assertThrows(ApiException.class, service::requireConfigured);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }

    @Test
    void requireConfiguredFailsWhenClientMissing() {
        S3Properties properties = new S3Properties("ap-south-1", "bucket", "profiles", 1000, 60, java.util.Set.of());
        when(s3ClientProvider.getIfAvailable()).thenReturn(null);
        S3StorageService service = new S3StorageService(properties, s3ClientProvider, s3PresignerProvider);
        ApiException ex = assertThrows(ApiException.class, service::requireConfigured);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
    }
}
