package com.familyvault.vault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.familyvault.vault.domain.PasswordStrength;

class PasswordHealthAnalyzerTest {

    private final PasswordHealthAnalyzer analyzer = new PasswordHealthAnalyzer();

    @Test
    void scoresWeakShortPasswords() {
        assertEquals(PasswordStrength.WEAK, analyzer.analyze("abc"));
        assertEquals(PasswordStrength.WEAK, analyzer.analyze("password"));
    }

    @Test
    void scoresMediumPasswords() {
        assertEquals(PasswordStrength.MEDIUM, analyzer.analyze("Password1"));
    }

    @Test
    void scoresStrongPasswords() {
        assertEquals(PasswordStrength.STRONG, analyzer.analyze("Str0ng!Pass#99"));
    }
}
