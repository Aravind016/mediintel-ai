package com.mediintel.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
        this.signingKey = deriveHmacKey(jwtProperties.getSecret());
    }

    private SecretKey deriveHmacKey(String secret) {
        try {
            byte[] keyBytes = MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
            return Keys.hmacShaKeyFor(keyBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public String generateToken(CustomUserDetails userDetails) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtProperties.getExpirationMs());
        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim("uid", userDetails.getUserId())
                .claim("role", userDetails.getRole().name())
                .claim("tv", userDetails.getTokenVersion())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public Claims parseClaims(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(Claims claims, CustomUserDetails userDetails) {
        String subject = claims.getSubject();
        Integer tokenVersion = claims.get("tv", Integer.class);
        Date expiration = claims.getExpiration();
        return subject != null
                && subject.equalsIgnoreCase(userDetails.getUsername())
                && tokenVersion != null
                && tokenVersion.equals(userDetails.getTokenVersion())
                && expiration != null
                && expiration.after(new Date())
                && userDetails.isEnabled()
                && userDetails.isAccountNonLocked();
    }
}
