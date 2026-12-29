package com.spendwise.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234";

    private final JwtService jwtService = new JwtService(SECRET, 60);

    @Test
    void generatedToken_containsTheEmail() {
        String token = jwtService.generateToken("asha@test.com");

        assertThat(token.split("\\.")).hasSize(3); // header.payload.signature
        assertThat(jwtService.extractEmail(token)).isEqualTo("asha@test.com");
    }

    @Test
    void tamperedToken_isRejected() {
        String token = jwtService.generateToken("asha@test.com");
        String tampered = token.substring(0, token.length() - 2) + "xx"; // damage the signature

        assertThrows(JwtException.class, () -> jwtService.extractEmail(tampered));
    }

    @Test
    void tokenSignedWithAnotherSecret_isRejected() {
        JwtService other = new JwtService("another-secret-another-secret-123456", 60);
        String foreignToken = other.generateToken("asha@test.com");

        assertThrows(JwtException.class, () -> jwtService.extractEmail(foreignToken));
    }

    @Test
    void expiredToken_isRejected() {
        JwtService shortLived = new JwtService(SECRET, -1); // expired one minute ago
        String token = shortLived.generateToken("asha@test.com");

        assertThrows(JwtException.class, () -> jwtService.extractEmail(token));
    }

    @Test
    void garbageText_isRejected() {
        assertThrows(JwtException.class, () -> jwtService.extractEmail("not-a-jwt"));
    }

    @Test
    void tooShortSecret_isRejectedAtStartup() {
        assertThrows(RuntimeException.class, () -> new JwtService("short", 60));
    }
}
