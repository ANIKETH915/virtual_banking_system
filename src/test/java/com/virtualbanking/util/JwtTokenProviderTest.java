package com.virtualbanking.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

public class JwtTokenProviderTest {

    private static final String STRONG_SECRET = "secure-production-ready-jwt-secret-key-with-256-bits-entropy!";
    private static final String WEAK_SECRET = "too-short-secret-key";

    @Test
    @DisplayName("Valid strong secret initializes signing key successfully")
    void testInit_ValidStrongSecret() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", STRONG_SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", 86400000L);

        assertDoesNotThrow(provider::init);
        assertNotNull(provider.getSigningKey());
        assertEquals(86400000L, provider.getJwtExpirationMs());
    }

    @Test
    @DisplayName("Missing null or whitespace secret throws IllegalStateException")
    void testInit_MissingSecret_ThrowsException() {
        JwtTokenProvider nullProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(nullProvider, "jwtSecret", null);
        IllegalStateException exNull = assertThrows(IllegalStateException.class, nullProvider::init);
        assertTrue(exNull.getMessage().contains("missing or empty"));

        JwtTokenProvider emptyProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(emptyProvider, "jwtSecret", "   ");
        IllegalStateException exEmpty = assertThrows(IllegalStateException.class, emptyProvider::init);
        assertTrue(exEmpty.getMessage().contains("missing or empty"));
    }

    @Test
    @DisplayName("Weak secret below 32 bytes throws IllegalStateException")
    void testInit_WeakSecret_ThrowsException() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", WEAK_SECRET);

        IllegalStateException ex = assertThrows(IllegalStateException.class, provider::init);
        assertTrue(ex.getMessage().contains("too weak"));
        assertTrue(ex.getMessage().contains("minimum length of 32"));
    }

    @Test
    @DisplayName("Startup validation error message never leaks the actual secret")
    void testInit_WeakSecret_DoesNotLeakSecretInException() {
        String sensitiveSecret = "my-super-secret-pw";
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", sensitiveSecret);

        IllegalStateException ex = assertThrows(IllegalStateException.class, provider::init);
        assertFalse(ex.getMessage().contains(sensitiveSecret), "Exception message must never contain the actual secret!");
    }

    @Test
    @DisplayName("Token generation and validation roundtrip succeeds")
    void testTokenGenerationAndValidation() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", STRONG_SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", 3600000L);
        provider.init();

        String token = provider.generateTokenFromUsername("johndoe");
        assertNotNull(token);
        assertTrue(provider.validateToken(token));
        assertEquals("johndoe", provider.getUsernameFromJwt(token));
    }

    @Test
    @DisplayName("Token generation from Spring Security Authentication principal succeeds")
    void testGenerateToken_FromAuthentication() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", STRONG_SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", 3600000L);
        provider.init();

        User principal = new User("admin", "pass", Collections.emptyList());
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        String token = provider.generateToken(auth);
        assertNotNull(token);
        assertTrue(provider.validateToken(token));
        assertEquals("admin", provider.getUsernameFromJwt(token));
    }

    @Test
    @DisplayName("Validation fails gracefully on invalid or tampered tokens")
    void testValidateToken_InvalidTokens() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", STRONG_SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpirationMs", 3600000L);
        provider.init();

        assertFalse(provider.validateToken(null));
        assertFalse(provider.validateToken(""));
        assertFalse(provider.validateToken("invalid.jwt.token.string"));

        String differentSecret = "completely-different-signing-key-for-testing-tampering!!";
        JwtTokenProvider otherProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(otherProvider, "jwtSecret", differentSecret);
        ReflectionTestUtils.setField(otherProvider, "jwtExpirationMs", 3600000L);
        otherProvider.init();

        String foreignToken = otherProvider.generateTokenFromUsername("hacker");
        assertFalse(provider.validateToken(foreignToken));
    }
}