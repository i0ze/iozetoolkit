package net.ioze.toolkit.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.function.Function;

/**
 * Utility for handling JSON Web Tokens (JWT).
 */
public class JwtUtils {

    private final SecretKey key;
    private final long expirationTime;

    /**
     * Constructs a JwtUtils instance.
     * @param secret The secret key string (must be at least 32 characters for HS256).
     * @param expirationMillis Token expiration in milliseconds.
     */
    public JwtUtils(String secret, long expirationMillis) {
        if (secret.length() < 32) {
            throw new IllegalArgumentException("Secret key must be at least 32 characters long");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationTime = expirationMillis;
    }

    /**
     * Generates a token for a user.
     * @param subject The user identifier (e.g. username or ID).
     * @param claims Additional claims (e.g. role).
     * @return The signed JWT string.
     */
    public String generateToken(String subject, Map<String, Object> claims) {
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(key)
                .compact();
    }

    /**
     * Generates a token with just a subject.
     * @param subject The user identifier.
     * @return The signed JWT string.
     */
    public String generateToken(String subject) {
        return generateToken(subject, Map.of());
    }

    /**
     * Validates the token and returns the Claims if valid.
     * @param token The JWT string.
     * @return The Claims object.
     * @throws io.jsonwebtoken.JwtException if invalid or expired.
     */
    public Claims validateToken(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Extracts the subject from the token.
     * @param token The JWT string.
     * @return The subject (e.g. username).
     */
    public String extractSubject(String token) {
        return validateToken(token).getSubject();
    }

    /**
     * Extracts a specific claim.
     * @param token The JWT string.
     * @param claimKey The key of the claim.
     * @param type The type of the value.
     * @param <T> The return type.
     * @return The claim value.
     */
    public <T> T extractClaim(String token, String claimKey, Class<T> type) {
        return validateToken(token).get(claimKey, type);
    }
}