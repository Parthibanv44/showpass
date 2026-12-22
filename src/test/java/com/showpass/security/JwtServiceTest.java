package com.showpass.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();

        // Test-only Base64-encoded 256-bit key
        ReflectionTestUtils.setField(
                jwtService,
                "secret",
                "MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
        );

        ReflectionTestUtils.setField(
                jwtService,
                "expiration",
                900000L
        );
    }

    @Test
    void generateToken_shouldReturnValidToken() {
        String token = jwtService.generateToken("parthiban@example.com");

        assertNotNull(token);
        assertEquals(
                "parthiban@example.com",
                jwtService.extractEmail(token)
        );
    }

    @Test
    void isTokenValid_shouldReturnTrueForValidToken() {
        String token = jwtService.generateToken("parthiban@example.com");

        assertTrue(
                jwtService.isTokenValid(token, "parthiban@example.com")
        );
    }

    @Test
    void isTokenValid_shouldReturnFalseForDifferentEmail() {
        String token = jwtService.generateToken("parthiban@example.com");

        assertFalse(
                jwtService.isTokenValid(token, "other@example.com")
        );
    }

    @Test
    void isTokenValid_shouldReturnFalseForInvalidToken() {
        assertFalse(
                jwtService.isTokenValid("invalid.token.value",
                        "parthiban@example.com")
        );
    }
}