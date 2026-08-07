package com.familyvault.vault.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "familyvault.jwt")
public record JwtProperties(String secret) {
}
