package com.lifelink.security;

import com.lifelink.entity.AdminRecoveryCode;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.AdminRecoveryCodeRepository;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AdminTotpServiceTest {

    private UserRepository users;
    private AdminRecoveryCodeRepository recoveryCodes;
    private AtomicReference<Instant> nowRef;
    private Clock mutableClock;
    private AdminTotpService service;
    private User adminUser;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        recoveryCodes = mock(AdminRecoveryCodeRepository.class);
        nowRef = new AtomicReference<>(Instant.parse("2026-11-28T10:00:00Z"));
        mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return nowRef.get();
            }
        };
        service = new AdminTotpService(
                users,
                recoveryCodes,
                mutableClock,
                "unit-test-admin-totp-aes256-key-32bytes!",
                ""
        );
        adminUser = User.builder()
                .id(42L)
                .email("secadmin@goldenhour.org")
                .phone("9000000001")
                .passwordHash("hash")
                .role(Role.ADMIN)
                .enabled(true)
                .build();
        when(users.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(recoveryCodes.save(any(AdminRecoveryCode.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void base32AndAesGcmRoundTripProducesUniqueNonces() {
        String secret = AdminTotpService.generateBase32Secret();
        assertThat(secret).matches("^[A-Z2-7]{32}$");

        String enc1 = service.encryptSecret(secret);
        String enc2 = service.encryptSecret(secret);
        assertThat(enc1).isNotEqualTo(enc2);
        assertThat(enc1).doesNotContain(secret);
        assertThat(service.decryptSecret(enc1)).isEqualTo(secret);
        assertThat(service.decryptSecret(enc2)).isEqualTo(secret);
    }

    @Test
    void verifyCodeEnforcesTimeWindowBoundaryAndRejectsReplay() {
        String secret = AdminTotpService.generateBase32Secret();
        Instant base = Instant.parse("2026-11-28T10:00:00Z"); // step = 58821240

        String currentCode = AdminTotpService.generateCodeAt(secret, base);
        String prevStepCode = AdminTotpService.generateCodeAt(secret, base.minusSeconds(30));
        String nextStepCode = AdminTotpService.generateCodeAt(secret, base.plusSeconds(30));
        String expiredCode = AdminTotpService.generateCodeAt(secret, base.minusSeconds(60));
        String farFutureCode = AdminTotpService.generateCodeAt(secret, base.plusSeconds(60));

        assertThat(AdminTotpService.verifyCode(secret, currentCode, base, null).valid()).isTrue();
        assertThat(AdminTotpService.verifyCode(secret, prevStepCode, base, null).valid()).isTrue();
        assertThat(AdminTotpService.verifyCode(secret, nextStepCode, base, null).valid()).isTrue();
        assertThat(AdminTotpService.verifyCode(secret, expiredCode, base, null).valid()).isFalse();
        assertThat(AdminTotpService.verifyCode(secret, farFutureCode, base, null).valid()).isFalse();
        assertThat(AdminTotpService.verifyCode(secret, "000000", base, null).valid())
                .isEqualTo("000000".equals(currentCode) || "000000".equals(prevStepCode) || "000000".equals(nextStepCode));

        // Replay in the same window must be rejected once step is recorded
        AdminTotpService.VerificationResult firstUse = AdminTotpService.verifyCode(secret, currentCode, base, null);
        assertThat(firstUse.valid()).isTrue();
        AdminTotpService.VerificationResult replay = AdminTotpService.verifyCode(secret, currentCode, base, firstUse.matchedStep());
        assertThat(replay.valid()).isFalse();

        // Next window succeeds
        AdminTotpService.VerificationResult nextWindow = AdminTotpService.verifyCode(
                secret, nextStepCode, base.plusSeconds(30), firstUse.matchedStep());
        assertThat(nextWindow.valid()).isTrue();
    }

    @Test
    void enrollLoginReplayAndSingleUseRecoveryCodeFlow() {
        AdminTotpService.SetupPayload setup = service.beginSetup(adminUser);
        assertThat(setup.otpauthUri()).startsWith("otpauth://totp/GoldenHour:");
        assertThat(setup.otpauthUri()).contains("secret=" + setup.secret());
        assertThat(adminUser.isTotpEnabled()).isFalse();

        // Wrong code must fail
        assertThatThrownBy(() -> service.confirmSetup(adminUser, "123456".equals(AdminTotpService.generateCodeAt(setup.secret(), nowRef.get())) ? "654321" : "123456"))
                .isInstanceOf(ResponseStatusException.class);
        assertThat(adminUser.isTotpEnabled()).isFalse();

        // Confirm with valid code yields 10 hashed single-use recovery codes
        String confirmCode = AdminTotpService.generateCodeAt(setup.secret(), nowRef.get());
        List<String> codes = service.confirmSetup(adminUser, confirmCode);
        assertThat(adminUser.isTotpEnabled()).isTrue();
        assertThat(codes).hasSize(10);
        verify(recoveryCodes, times(10)).save(argThat(rc ->
                rc.getCodeHash() != null && rc.getCodeHash().length() == 64 && !codes.contains(rc.getCodeHash())));

        // Replay of the confirmation code in the same 30s step fails
        assertThat(service.consumeLoginSecondFactor(adminUser, confirmCode, null)).isFalse();

        // Advance 30s -> new code succeeds
        nowRef.set(nowRef.get().plusSeconds(30));
        String loginCode = AdminTotpService.generateCodeAt(setup.secret(), nowRef.get());
        assertThat(service.consumeLoginSecondFactor(adminUser, loginCode, null)).isTrue();
        assertThat(service.consumeLoginSecondFactor(adminUser, loginCode, null)).isFalse();

        // Recovery code is single-use
        String chosenRecovery = codes.get(0);
        AdminRecoveryCode stored = AdminRecoveryCode.builder().id(9L).user(adminUser).codeHash("h").usedAt(null).build();
        when(recoveryCodes.findByUserIdAndCodeHashAndUsedAtIsNull(eq(42L), anyString()))
                .thenReturn(Optional.of(stored))
                .thenReturn(Optional.empty());
        assertThat(service.consumeLoginSecondFactor(adminUser, null, chosenRecovery)).isTrue();
        assertThat(stored.getUsedAt()).isNotNull();
        assertThat(service.consumeLoginSecondFactor(adminUser, null, chosenRecovery)).isFalse();
    }

    @Test
    void nonAdminCannotEnrollTwoFactor() {
        User donor = User.builder().id(7L).email("d@gmail.com").role(Role.DONOR).build();
        assertThatThrownBy(() -> service.beginSetup(donor))
                .isInstanceOf(ResponseStatusException.class);
    }
}
