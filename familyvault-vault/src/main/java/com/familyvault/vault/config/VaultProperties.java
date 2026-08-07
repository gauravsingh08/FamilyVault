package com.familyvault.vault.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "familyvault.vault")
public record VaultProperties(String encryptionKey) {
}
