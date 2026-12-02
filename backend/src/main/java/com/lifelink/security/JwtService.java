package com.lifelink.security;

import com.lifelink.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {
    private static final String EXPECTED_ALG = "HS256";

    private final SecretKey key;
    private final long accessMs;
    private final long refreshMs;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration}") long accessMs,
                      @Value("${jwt.refresh-expiration}") long refreshMs) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessMs = accessMs;
        this.refreshMs = refreshMs;
    }

    public String generateAccessToken(User u) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(u.getId()))
                .claim("email", u.getEmail())
                .claim("role", u.getRole().name())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + accessMs))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public long accessExpiryMs() {
        return accessMs;
    }

    public long refreshExpiryMs() {
        return refreshMs;
    }

    /** Throws a JwtException if the token is invalid, expired, or uses an unexpected signing algorithm. */
    public AuthUser parse(String token) {
        Jws<Claims> jws = Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
        String alg = jws.getHeader() != null ? jws.getHeader().getAlgorithm() : null;
        if (!EXPECTED_ALG.equals(alg)) {
            throw new JwtException("Unexpected JWT algorithm: " + alg);
        }
        Claims c = jws.getPayload();
        return new AuthUser(Long.valueOf(c.getSubject()), c.get("email", String.class), c.get("role", String.class));
    }
}
