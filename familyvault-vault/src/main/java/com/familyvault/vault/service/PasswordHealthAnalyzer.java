package com.familyvault.vault.service;

import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.familyvault.vault.domain.PasswordStrength;

@Service
public class PasswordHealthAnalyzer {

    private static final Pattern HAS_LOWER = Pattern.compile("[a-z]");
    private static final Pattern HAS_UPPER = Pattern.compile("[A-Z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("\\d");
    private static final Pattern HAS_SPECIAL = Pattern.compile("[^a-zA-Z0-9]");

    public PasswordStrength analyze(String password) {
        if (password == null || password.isEmpty()) {
            return PasswordStrength.WEAK;
        }
        int score = 0;
        if (password.length() >= 8) {
            score++;
        }
        if (password.length() >= 12) {
            score++;
        }
        if (HAS_LOWER.matcher(password).find() && HAS_UPPER.matcher(password).find()) {
            score++;
        }
        if (HAS_DIGIT.matcher(password).find()) {
            score++;
        }
        if (HAS_SPECIAL.matcher(password).find()) {
            score++;
        }
        if (score <= 2) {
            return PasswordStrength.WEAK;
        }
        if (score <= 3) {
            return PasswordStrength.MEDIUM;
        }
        return PasswordStrength.STRONG;
    }

    public String recommendation(PasswordStrength strength) {
        return switch (strength) {
            case WEAK -> "Use at least 12 characters with mixed case, numbers, and symbols";
            case MEDIUM -> "Add length or special characters to strengthen this password";
            case STRONG -> "Looks good — rotate periodically and avoid reuse";
        };
    }
}
