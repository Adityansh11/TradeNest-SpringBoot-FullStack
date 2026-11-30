package com.adityansh.tradenest.common.web;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/** Issues and verifies HS256 JWTs. All services share the same secret (tradenest.jwt.secret). */
public class JwtService {

    private static final String ISSUER = "tradenest";

    private final SecretKey key;
    private final long expiryMinutes;

    public JwtService(String secret, long expiryMinutes) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("tradenest.jwt.secret (JWT_SECRET) must be at least 32 characters");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiryMinutes = expiryMinutes;
    }

    public Instant expiryFromNow() {
        return Instant.now().plusSeconds(expiryMinutes * 60);
    }

    public String issue(Long userId, String username, String role, Instant expiresAt) {
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
    }

    /** @throws JwtException if the token is tampered, expired or from another issuer */
    public AuthUser parse(String token) {
        Claims c = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build()
                .parseSignedClaims(token).getPayload();
        String role = c.get("role", String.class);
        return new AuthUser(Long.valueOf(c.getSubject()), c.get("username", String.class), role == null ? "USER" : role);
    }
}
