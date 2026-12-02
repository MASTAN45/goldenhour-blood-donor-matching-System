package com.lifelink.security;

import com.lifelink.entity.RefreshToken;
import com.lifelink.entity.User;
import com.lifelink.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository refreshTokens;
    private final JwtService jwt;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public RefreshTokenService(RefreshTokenRepository refreshTokens, JwtService jwt, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.jwt = jwt;
        this.clock = clock != null ? clock : Clock.system(ZoneId.of("Asia/Kolkata"));
    }

    public record RotationResult(User user, String rawToken) {}

    @Transactional
    public String issue(User user) {
        LocalDateTime now = LocalDateTime.now(clock);
        String familyId = UUID.randomUUID().toString();
        String raw = generateRawToken();
        String hash = hashToken(raw);
        refreshTokens.save(RefreshToken.builder()
                .user(user)
                .tokenHash(hash)
                .familyId(familyId)
                .expiresAt(now.plus(Duration.ofMillis(jwt.refreshExpiryMs())))
                .build());
        return raw;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public RotationResult rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
        String hash = hashToken(rawToken);
        RefreshToken rt = refreshTokens.findByTokenHash(hash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));

        LocalDateTime now = LocalDateTime.now(clock);
        if (rt.getRevokedAt() != null || rt.getUsedAt() != null) {
            refreshTokens.revokeFamily(rt.getFamilyId(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or reused refresh token");
        }

        User user = rt.getUser();
        if (!rt.getExpiresAt().isAfter(now) || !user.isEnabled()) {
            refreshTokens.revokeFamily(rt.getFamilyId(), now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }

        String newRaw = generateRawToken();
        String newHash = hashToken(newRaw);
        rt.setUsedAt(now);
        rt.setReplacedByHash(newHash);
        refreshTokens.save(rt);

        refreshTokens.save(RefreshToken.builder()
                .user(user)
                .tokenHash(newHash)
                .familyId(rt.getFamilyId())
                .expiresAt(now.plus(Duration.ofMillis(jwt.refreshExpiryMs())))
                .build());

        return new RotationResult(user, newRaw);
    }

    @Transactional
    public void revokeByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        refreshTokens.findByTokenHash(hashToken(rawToken)).ifPresent(rt ->
                refreshTokens.revokeFamily(rt.getFamilyId(), LocalDateTime.now(clock)));
    }

    public static String hashToken(String rawToken) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private String generateRawToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
