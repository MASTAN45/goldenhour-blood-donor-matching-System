package com.lifelink.security;

import com.lifelink.entity.AdminRecoveryCode;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.AdminRecoveryCodeRepository;
import com.lifelink.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * RFC 6238 TOTP (HMAC-SHA1, 6 digits, 30s period, +/- 1 step window) and
 * AES-256-GCM encrypted secret + single-use recovery code manager for ADMIN users.
 */
@Service
public class AdminTotpService {

    public static final String ISSUER = "GoldenHour";
    public static final int PERIOD_SECONDS = 30;
    public static final int DIGITS = 6;
    public static final int RECOVERY_CODE_COUNT = 10;

    private static final int SECRET_BYTES = 20;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final int STEP_SKEW_WINDOW = 1;
    private static final char[] BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();
    private static final char[] RECOVERY_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public record SetupPayload(String secret, String otpauthUri, String issuer, String account) {}

    public record TotpStatus(boolean enabled, LocalDateTime verifiedAt, long remainingRecoveryCodes) {}

    public record VerificationResult(boolean valid, long matchedStep) {}

    private final UserRepository users;
    private final AdminRecoveryCodeRepository recoveryCodes;
    private final Clock clock;
    private final byte[] aesKey;

    @Autowired
    public AdminTotpService(
            UserRepository users,
            AdminRecoveryCodeRepository recoveryCodes,
            Clock clock,
            @Value("${admin.totp.encryption-key:}") String configuredKey,
            @Value("${app.secret-key:}") String fallbackAppSecret) {
        this.users = users;
        this.recoveryCodes = recoveryCodes;
        this.clock = clock != null ? clock : Clock.system(ZoneId.of("Asia/Kolkata"));
        String keyMaterial = (configuredKey != null && !configuredKey.isBlank())
                ? configuredKey.trim()
                : (fallbackAppSecret != null ? fallbackAppSecret.trim() : "");
        if (keyMaterial.length() < 16) {
            throw new IllegalStateException("TOTP encryption key material is not configured");
        }
        this.aesKey = sha256Bytes(keyMaterial);
    }

    public TotpStatus getStatus(User user) {
        requireAdmin(user);
        long remaining = recoveryCodes.countByUserIdAndUsedAtIsNull(user.getId());
        return new TotpStatus(user.isTotpEnabled(), user.getTotpVerifiedAt(), remaining);
    }

    @Transactional
    public SetupPayload beginSetup(User user) {
        requireAdmin(user);
        String base32Secret = generateBase32Secret();
        user.setTotpSecretEnc(encryptSecret(base32Secret));
        user.setTotpEnabled(false);
        user.setTotpVerifiedAt(null);
        user.setTotpLastUsedStep(null);
        users.save(user);
        recoveryCodes.deleteByUserId(user.getId());
        return new SetupPayload(base32Secret, buildOtpAuthUri(user.getEmail(), base32Secret), ISSUER, user.getEmail());
    }

    @Transactional
    public List<String> confirmSetup(User user, String code) {
        requireAdmin(user);
        if (user.getTotpSecretEnc() == null || user.getTotpSecretEnc().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start 2FA setup before verifying a code.");
        }
        String secret = decryptSecret(user.getTotpSecretEnc());
        VerificationResult res = verifyCode(secret, code, clock.instant(), user.getTotpLastUsedStep());
        if (!res.valid()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid authenticator verification code.");
        }
        user.setTotpEnabled(true);
        user.setTotpVerifiedAt(LocalDateTime.now(clock));
        user.setTotpLastUsedStep(res.matchedStep());
        users.save(user);
        return issueRecoveryCodes(user);
    }

    @Transactional
    public List<String> regenerateRecoveryCodes(User user, String currentTotpCode) {
        requireAdmin(user);
        if (!user.isTotpEnabled() || user.getTotpSecretEnc() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "2FA is not enabled for this account.");
        }
        verifyActiveTotpAndAdvanceStep(user, currentTotpCode, HttpStatus.UNAUTHORIZED, "Invalid two-factor code.");
        return issueRecoveryCodes(user);
    }

    @Transactional
    public void disable(User user, String totpCode, String recoveryCode) {
        requireAdmin(user);
        if (!user.isTotpEnabled()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "2FA is already disabled.");
        }
        if (!consumeLoginSecondFactor(user, totpCode, recoveryCode)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid two-factor authentication code.");
        }
        user.setTotpEnabled(false);
        user.setTotpSecretEnc(null);
        user.setTotpVerifiedAt(null);
        user.setTotpLastUsedStep(null);
        users.save(user);
        recoveryCodes.deleteByUserId(user.getId());
    }

    /**
     * Verifies either a 6-digit TOTP code (with step replay guard) or a single-use recovery code.
     * Returns true if verified; returns false if the provided code is invalid/reused.
     */
    @Transactional
    public boolean consumeLoginSecondFactor(User user, String totpCode, String recoveryCode) {
        if (user == null || !user.isTotpEnabled() || user.getTotpSecretEnc() == null) {
            return false;
        }
        if (totpCode != null && !totpCode.isBlank()) {
            String secret = decryptSecret(user.getTotpSecretEnc());
            VerificationResult res = verifyCode(secret, totpCode, clock.instant(), user.getTotpLastUsedStep());
            if (!res.valid()) {
                return false;
            }
            user.setTotpLastUsedStep(res.matchedStep());
            users.save(user);
            return true;
        }
        if (recoveryCode != null && !recoveryCode.isBlank()) {
            String normalized = normalizeRecoveryCode(recoveryCode);
            if (normalized == null) {
                return false;
            }
            String hash = sha256Hex(normalized);
            AdminRecoveryCode match = recoveryCodes
                    .findByUserIdAndCodeHashAndUsedAtIsNull(user.getId(), hash)
                    .orElse(null);
            if (match == null) {
                return false;
            }
            match.setUsedAt(LocalDateTime.now(clock));
            recoveryCodes.save(match);
            return true;
        }
        return false;
    }

    public String encryptSecret(String plaintextSecret) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintextSecret.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(ciphertext);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt TOTP secret", ex);
        }
    }

    public String decryptSecret(String storedCiphertext) {
        try {
            String[] parts = storedCiphertext.split(":", 2);
            if (parts.length != 2) {
                throw new IllegalStateException("Malformed encrypted TOTP secret");
            }
            byte[] iv = Base64.getDecoder().decode(parts[0]);
            byte[] ciphertext = Base64.getDecoder().decode(parts[1]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(aesKey, "AES"), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plain = cipher.doFinal(ciphertext);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to decrypt TOTP secret", ex);
        }
    }

    public static String generateBase32Secret() {
        byte[] bytes = new byte[SECRET_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return encodeBase32(bytes);
    }

    public static String buildOtpAuthUri(String email, String base32Secret) {
        String label = URLEncoder.encode(ISSUER, StandardCharsets.UTF_8).replace("+", "%20")
                + ":"
                + URLEncoder.encode(email, StandardCharsets.UTF_8).replace("+", "%20");
        String issuerParam = URLEncoder.encode(ISSUER, StandardCharsets.UTF_8).replace("+", "%20");
        return "otpauth://totp/" + label
                + "?secret=" + base32Secret
                + "&issuer=" + issuerParam
                + "&algorithm=SHA1&digits=" + DIGITS
                + "&period=" + PERIOD_SECONDS;
    }

    public static String generateCodeAt(String base32Secret, Instant timestamp) {
        long step = Math.floorDiv(timestamp.getEpochSecond(), PERIOD_SECONDS);
        return generateCodeForStep(decodeBase32(base32Secret), step);
    }

    public static VerificationResult verifyCode(String base32Secret, String code, Instant timestamp, Long lastUsedStep) {
        if (base32Secret == null || code == null) {
            return new VerificationResult(false, -1L);
        }
        String cleanCode = code.replaceAll("[\\s-]+", "");
        if (!cleanCode.matches("^\\d{" + DIGITS + "}$")) {
            return new VerificationResult(false, -1L);
        }
        byte[] secretBytes = decodeBase32(base32Secret);
        long currentStep = Math.floorDiv(timestamp.getEpochSecond(), PERIOD_SECONDS);
        int[] offsets = {0, -STEP_SKEW_WINDOW, STEP_SKEW_WINDOW};
        byte[] inputBytes = cleanCode.getBytes(StandardCharsets.UTF_8);

        for (int delta : offsets) {
            long candidateStep = currentStep + delta;
            if (candidateStep < 0) continue;
            if (lastUsedStep != null && candidateStep <= lastUsedStep) continue;
            String expected = generateCodeForStep(secretBytes, candidateStep);
            if (MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), inputBytes)) {
                return new VerificationResult(true, candidateStep);
            }
        }
        return new VerificationResult(false, -1L);
    }

    private void verifyActiveTotpAndAdvanceStep(User user, String totpCode, HttpStatus failStatus, String failMsg) {
        String secret = decryptSecret(user.getTotpSecretEnc());
        VerificationResult res = verifyCode(secret, totpCode, clock.instant(), user.getTotpLastUsedStep());
        if (!res.valid()) {
            throw new ResponseStatusException(failStatus, failMsg);
        }
        user.setTotpLastUsedStep(res.matchedStep());
        users.save(user);
    }

    private List<String> issueRecoveryCodes(User user) {
        recoveryCodes.deleteByUserId(user.getId());
        recoveryCodes.flush();
        List<String> plaintext = new ArrayList<>(RECOVERY_CODE_COUNT);
        for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
            String raw = randomRecoveryToken();
            String formatted = raw.substring(0, 4) + "-" + raw.substring(4);
            plaintext.add(formatted);
            recoveryCodes.save(AdminRecoveryCode.builder()
                    .user(user)
                    .codeHash(sha256Hex(raw))
                    .build());
        }
        return plaintext;
    }

    private static String randomRecoveryToken() {
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(RECOVERY_ALPHABET[SECURE_RANDOM.nextInt(RECOVERY_ALPHABET.length)]);
        }
        return sb.toString();
    }

    private static String normalizeRecoveryCode(String raw) {
        if (raw == null) return null;
        String clean = raw.replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        return clean.matches("^[A-Z0-9]{8}$") ? clean : null;
    }

    private static void requireAdmin(User user) {
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Two-factor setup is restricted to ADMIN accounts.");
        }
    }

    static String generateCodeForStep(byte[] secretBytes, long step) {
        try {
            byte[] counter = ByteBuffer.allocate(8).putLong(step).array();
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secretBytes, "HmacSHA1"));
            byte[] hmac = mac.doFinal(counter);
            int offset = hmac[hmac.length - 1] & 0x0f;
            int binary = ((hmac[offset] & 0x7f) << 24)
                    | ((hmac[offset + 1] & 0xff) << 16)
                    | ((hmac[offset + 2] & 0xff) << 8)
                    | (hmac[offset + 3] & 0xff);
            int otp = binary % 1_000_000;
            return String.format(Locale.ROOT, "%0" + DIGITS + "d", otp);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA1 failed", ex);
        }
    }

    static String encodeBase32(byte[] data) {
        StringBuilder out = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xff);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                int index = (buffer >> (bitsLeft - 5)) & 0x1f;
                bitsLeft -= 5;
                out.append(BASE32_ALPHABET[index]);
            }
        }
        if (bitsLeft > 0) {
            int index = (buffer << (5 - bitsLeft)) & 0x1f;
            out.append(BASE32_ALPHABET[index]);
        }
        return out.toString();
    }

    static byte[] decodeBase32(String input) {
        String normalized = input.replaceAll("[=\\s-]+", "").toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Empty Base32 secret");
        }
        byte[] out = new byte[(normalized.length() * 5) / 8];
        int buffer = 0;
        int bitsLeft = 0;
        int count = 0;
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            int val = -1;
            if (c >= 'A' && c <= 'Z') {
                val = c - 'A';
            } else if (c >= '2' && c <= '7') {
                val = 26 + (c - '2');
            }
            if (val < 0) {
                throw new IllegalArgumentException("Invalid Base32 character: " + c);
            }
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                out[count++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xff);
                bitsLeft -= 8;
            }
        }
        return Arrays.copyOf(out, count);
    }

    private static byte[] sha256Bytes(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String sha256Hex(String text) {
        return HexFormat.of().formatHex(sha256Bytes(text));
    }
}
