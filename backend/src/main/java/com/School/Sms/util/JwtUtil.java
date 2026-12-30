package com.School.Sms.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.Locale;
import java.util.Optional;

@Component
public class JwtUtil {

    public record TokenClaims(String username, String role) {}

    private final Key key;
    private final long expirationMs;

    public JwtUtil(@Value("${jwt.secret:change-this-secret-to-a-strong-random-value-with-sufficient-length}") String secret,
                   @Value("${jwt.expiration-ms:3600000}") long expirationMs) {
        if (secret != null && !secret.isBlank() && secret.getBytes(StandardCharsets.UTF_8).length >= 32) {
            this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        } else {
            this.key = Keys.secretKeyFor(SignatureAlgorithm.HS256);
        }
        this.expirationMs = expirationMs;
    }

    public String generateToken(String subject, String role) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + expirationMs);
        String normalizedRole = role == null ? null : role.trim().toUpperCase(Locale.ROOT);
        return Jwts.builder()
                .setSubject(subject)
                .claim("role", normalizedRole)
                .setIssuedAt(now)
                .setExpiration(exp)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Optional<TokenClaims> parseToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            String subject = claims.getSubject();
            String role = claims.get("role", String.class);
            if (subject == null || subject.isBlank() || role == null || role.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(new TokenClaims(subject.trim(), role.trim().toUpperCase(Locale.ROOT)));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
