package com.School.Sms.util;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private static final String SECRET = "test-jwt-secret-key-with-at-least-thirty-two-bytes";

    @Test
    void generateAndParseRoundTripsUsernameAndUppercasedRole() {
        JwtUtil jwtUtil = new JwtUtil(SECRET, 60_000);

        String token = jwtUtil.generateToken("admin", "admin");
        Optional<JwtUtil.TokenClaims> parsed = jwtUtil.parseToken(token);

        assertTrue(parsed.isPresent());
        assertEquals("admin", parsed.get().username());
        assertEquals("ADMIN", parsed.get().role());
    }

    @Test
    void expiredTokenReturnsEmpty() {
        JwtUtil jwtUtil = new JwtUtil(SECRET, -1_000);

        String token = jwtUtil.generateToken("student", "STUDENT");

        assertTrue(jwtUtil.parseToken(token).isEmpty());
    }

    @Test
    void tokenSignedWithDifferentSecretReturnsEmpty() {
        JwtUtil issuer = new JwtUtil(SECRET, 60_000);
        JwtUtil verifier = new JwtUtil("different-jwt-secret-key-with-at-least-thirty-two-bytes", 60_000);

        String token = issuer.generateToken("teacher", "TEACHER");

        assertTrue(verifier.parseToken(token).isEmpty());
    }

    @Test
    void malformedAndBlankTokensReturnEmpty() {
        JwtUtil jwtUtil = new JwtUtil(SECRET, 60_000);

        assertTrue(jwtUtil.parseToken(null).isEmpty());
        assertTrue(jwtUtil.parseToken("   ").isEmpty());
        assertTrue(jwtUtil.parseToken("not-a-jwt-token").isEmpty());
    }
}
