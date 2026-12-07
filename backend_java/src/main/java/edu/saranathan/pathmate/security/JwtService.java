package edu.saranathan.pathmate.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${pathmate.jwt.secret:pathmate-production-auth-secret-2026}") String secret,
            @Value("${pathmate.jwt.expiration-ms:604800000}") long expirationMs
    ) {
        this.signingKey = buildKey(secret);
        this.expirationMs = expirationMs;
    }

    private SecretKey buildKey(String secret) {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            try {
                keyBytes = MessageDigest.getInstance("SHA-256").digest(keyBytes);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException("SHA-256 unavailable", e);
            }
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(Map<String, Object> extraClaims, String subject) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        Map<String, Object> claims = new HashMap<>(extraClaims);
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public Claims parseAndValidate(String token) throws ExpiredJwtException {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public AuthenticatedUser toAuthenticatedUser(Claims claims) {
        String id = str(claims.get("id"));
        if (id == null) id = str(claims.get("userId"));
        if (id == null) id = claims.getSubject();
        String userId = str(claims.get("userId"));
        if (userId == null) userId = id;

        return new AuthenticatedUser(
                id,
                userId,
                str(claims.get("email")),
                str(claims.get("username")),
                strOrDefault(claims.get("role"), "student"),
                strOrDefault(claims.get("status"), "active"),
                str(claims.get("department")),
                str(claims.get("full_name"))
        );
    }

    private static String str(Object obj) {
        return obj == null ? null : String.valueOf(obj);
    }

    private static String strOrDefault(Object obj, String def) {
        String s = str(obj);
        return (s == null || s.isBlank()) ? def : s;
    }
}
