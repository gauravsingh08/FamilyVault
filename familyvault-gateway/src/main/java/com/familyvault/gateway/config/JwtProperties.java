package com.familyvault.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "familyvault.jwt")
public record JwtProperties(String secret) {
}
