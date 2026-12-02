# GoldenHour Security Policy & Operations Guide

## 1. Public Development Defaults Warning
Earlier development commits and `application.properties` fallbacks used local demo placeholders such as:
- Local dev DB password placeholders
- Development fallback JWT/HMAC keys (`your-secret-key-min-256-bits...`, `dev-secret-key...`)

**These defaults are public in git history and MUST NEVER be used in staging or production.**
`ProductionStartupGuard` refuses startup whenever `SPRING_PROFILES_ACTIVE=prod` detects default secrets, weak JWT keys (`< 32` bytes), default database passwords, wildcard/localhost/non-HTTPS `CORS_ORIGINS`, enabled seed/demo logins, missing Brevo/Turnstile keys when enabled, Swagger enabled, or Actuator endpoints beyond `/actuator/health`.

## 2. Secret Leak Incident Runbook ("What To Do If A Secret Leaks")
1. **Contain & Rotate Immediately**
   - Generate a replacement secret (`JWT_SECRET`, `APP_SECRET_KEY`, `DB_PASSWORD`, `BREVO_API_KEY`, `TURNSTILE_SECRET_KEY`, or TOTP encryption key).
   - Apply the rotated secret to hosting environment variables (Render / Vercel / database secrets manager) and redeploy.
2. **Revoke Active Sessions & Credentials**
   - Rotating `JWT_SECRET` invalidates all outstanding short-lived JWT access tokens (15–30 min lifetime).
   - Clear/revoke active refresh token families in `refresh_tokens` (`UPDATE refresh_tokens SET revoked_at = NOW() WHERE revoked_at IS NULL`).
   - Rotate compromised MySQL database credentials and revoke old grants.
3. **Audit & Investigate**
   - Query `audit_logs`, `password_reset_audits`, and email outbox logs for suspicious donor PII reveals, exports, suspensions, or reset bursts.
4. **Clean Git History (If Committed)**
   - Never rely solely on a delete commit. Rewrite affected refs (`git filter-repo --invert-paths` or string replacement) and force-push protected branches after team coordination.
   - Verify CI Gitleaks (`secrets-scan` job) and `frontend/scripts/scan-secrets.js` pass.

## 3. Transport, Headers & Secrets Policy
- **Frontend public env allow-list**: Only `VITE_API_URL` (`https://`), `VITE_WS_URL` (`wss://`), `VITE_TURNSTILE_SITE_KEY`, and `VITE_SHOW_DEMO_LOGINS` are permitted. Build fails if secrets, private keys, non-allowlisted `VITE_*` vars, source maps, localhost URLs, or console calls enter `frontend/dist/`.
- **Password Reset & Verification Links**: Global pages use `Referrer-Policy: strict-origin-when-cross-origin` so map basemap providers receive origin referrers, while `/reset-password` and `/verify-email` enforce `Referrer-Policy: no-referrer` (server/Vercel header + `<meta name="referrer" content="no-referrer" />`) and pass tokens only in URL `#token=` fragments (32 random `SecureRandom` bytes stored hashed with SHA-256).

## 4. Webhook Signatures (Control 09 — Currently NOT APPLICABLE)
- GoldenHour has **no inbound webhook endpoints** today.
- **Future rule**: Before accepting any inbound webhook (e.g., Brevo delivery events, SMS providers, payment gateways), every webhook handler MUST verify an HMAC-SHA256 signature header in constant time (`MessageDigest.isEqual`) against a dedicated webhook secret, validate a signed timestamp within a +/-5 minute tolerance window to block replay attacks, and reject invalid requests with `401 Unauthorized` before parsing/processing payloads.

## 5. Multi-Factor Authentication (Control 14)
- **Provider / Infrastructure Level (Manual Action Required Before Production)**:
  - Enable hardware key / TOTP 2FA on **GitHub** (all repository maintainers and release engineers).
  - Enable 2FA on **Vercel** (frontend deployment team).
  - Enable 2FA on database hosting, Render/cloud backend host, Brevo, and Cloudflare Turnstile dashboards.
- **Application Level (Admin Console)**:
  - Admin accounts enforce 10-minute password step-up confirmation before donor PII reveals, account suspensions/reactivations, CSV exports, and 2FA setup/disable/regeneration (`AdminStepUpService`).
  - Admin TOTP 2FA (RFC 6238 HMAC-SHA1, 6-digit, 30s period, +/-1 step window with strict per-step replay guard) uses AES-256-GCM encrypted secrets (`ADMIN_TOTP_ENCRYPTION_KEY`) and 10 SHA-256-hashed single-use recovery codes (`V63__admin_totp_2fa.sql`, `AdminTotpService`, `AdminTotpController`, `AdminTwoFactorCard.jsx`, verified by `AdminTotpServiceTest`, `AdminTotpIntegrationTest`, and `stage3Totp.test.jsx`).
  - Once enrolled, `/api/v1/auth/login` demands `TOTP_REQUIRED` (`403`) on password-only logins and protects OTP challenges with progressive admin failure throttling (`LoginThrottleService`).

## 6. Database Access Control, Least Privilege & Data Retention (Control 03)
- **Least-privilege MySQL accounts**: Provisioned via [mysql-least-privilege.sql](../scripts/mysql-least-privilege.sql):
  - `goldenhour_app` receives only `SELECT, INSERT, UPDATE, DELETE` (`REQUIRE SSL`) with zero DDL (`CREATE`/`ALTER`/`DROP`).
  - `goldenhour_migrator` holds DDL grants and is supplied only to Flyway at deploy time (`FLYWAY_USER`, `FLYWAY_PASSWORD`).
- **Transport Encryption & Access**: `ProductionStartupGuard` blocks startup if `DB_URL` disables SSL or omits required TLS (`useSSL=true&requireSSL=true` or `sslMode=REQUIRED/VERIFY_CA/VERIFY_IDENTITY`). Production databases should not open ports beyond the cloud host / private allow-list.
- **PII Log Masking & Retention**: `PiiMaskingConverter` (`logback-spring.xml`) redacts emails, phone numbers, JWTs, reset/verification tokens, Brevo keys, and password/secret values from logs. `DataRetentionCleanupJob` runs daily at 02:30 IST to purge expired/revoked refresh tokens, expired reset/verification tokens, and processed `email_outbox` rows older than 90 days.
- **Donor Consent**: Donor registration (`V62`) stores `privacy_policy_version` (`2026-11-v1`), `privacy_consent_at`, `health_consent_at`, and `location_consent_at`.

## 7. Input Validation, Output Safety & Rate Limits (Controls 05, 06, 11)
- **DTO Boundaries & Request Size**: `DtoBoundaryAndValidationTest` asserts zero `@Entity` types cross controller boundaries. `RequestBodySizeLimitFilter` enforces a hard 100 KB (`102,400` bytes) limit returning `413 PAYLOAD_TOO_LARGE` (`ApiError`).
- **Sanitization & Encoding**: `TextSanitizer` strips control chars and HTML tags across user/hospital/admin/chat/error text inputs. Email HTML templates escape dynamic values/URLs. Admin CSV exports neutralize formula prefixes (`=`, `+`, `-`, `@`, tab, CR) with `'`. Frontend source is verified free of `dangerouslySetInnerHTML`, `eval`, and `new Function`.
- **Rate Limits**: Login `10/min/IP` (+ progressive failure backoff), register `5/10min/IP`, forgot-password `3/hr/account` & `10/hr/IP`, refresh `30/min`, availability `40/min`, geo `20/min/IP`, accept `30/min/user`, create-request `10/hr/hospital`, admin export `10/hr/admin`, admin step-up `10/min`, admin routes `60/min`, WebSocket STOMP `30 frames/min`.
- **Dependency & SAST Auditing**: CI enforces `gitleaks`, `npm audit --omit=dev --audit-level=high`, OWASP `dependency-check-maven` (`failBuildOnCVSS=7`), and GitHub CodeQL (`java-kotlin`, `javascript-typescript`), alongside weekly Dependabot PRs.

## 8. Daily Backups, Tested Restore & Release Gate (Control 15)
- **Automated Backup & Restore Drill**: [backup.ps1](../scripts/backup.ps1) produces single-transaction compressed MySQL dumps (`.sql.gz`) with SHA-256 checksums and 30-day retention under git-ignored `backups/`. [restore-test.ps1](../scripts/restore-test.ps1) verifies checksums, restores into an isolated database (`lifelink_restore_check` or non-DBA scratch fallback), and asserts 100% table and row-count parity (measured MySQL 8.4 drill: 1.98s backup / 4.38s restore across 23 tables). See [BACKUP_RESTORE.md](BACKUP_RESTORE.md).
- **Container & Pre-Deploy Gate**: Non-root multi-stage [Dockerfile](../backend/Dockerfile), [DEPLOYMENT.md](DEPLOYMENT.md), and [predeploy-check.ps1](../scripts/predeploy-check.ps1) validate git tracked secrets, HTTPS/WSS production bundle, npm audit, and backend security tests.

## 9. 15-Control Security Matrix (Before vs After Prompt 7)

| # | Control | Stage 0 Audit | Post-Stage 3 Status | Primary Evidence |
|---|---|---|---|---|
| 01 | Secrets & API keys out of frontend bundle | PARTIAL | VERIFIED | `frontend/vite.config.js`, `scan-secrets.js`, `secretScan.test.js` |
| 02 | `.env` & key material git-ignored & untracked | PARTIAL | VERIFIED | `.gitignore`, `.env.example`, `.github/workflows/ci.yml` (`gitleaks`) |
| 03 | DB access control, least privilege, TLS, masking, consent | PARTIAL | VERIFIED | `OwnershipGuard`, `QueryParameterSafetyTest`, `mysql-least-privilege.sql`, `PiiMaskingConverter`, `V62`, `DonorConsentIntegrationTest` |
| 04 | Auth & authz on every route, IDOR, rotated JWT/refresh | PARTIAL | VERIFIED | `MethodSecurity` + `IDORMatrixIntegrationTest`, `AuthTokenAndThrottleIntegrationTest`, `JwtService`, `RefreshTokenService` |
| 05 | Rate limiting & bot protection | PARTIAL | VERIFIED | `RateLimitFilter`, `RateLimitProductionTest`, `StompAuthInterceptorRateLimitTest`, `TurnstileServiceTest` |
| 06 | Input validation, 100 KB limit, XSS/CSV safety, fuzz | PARTIAL | VERIFIED | `RequestBodySizeLimitFilter`, `DtoBoundaryAndValidationTest`, `CsvExportAndTemplateXssTest`, `InputValidationFuzzIntegrationTest`, `jaanuSafeRender.test.jsx` |
| 07 | HTTPS everywhere + CSP / HSTS / security headers | PARTIAL | VERIFIED | `frontend/vite.config.js`, `vercel.json`, `SecurityConfig`, `TransportErrorsAndProdProfileTest` |
| 08 | CORS exact origin lock-down (HTTP + WebSocket) | EXISTS | VERIFIED | `SecurityConfig`, `WebSocketConfig`, `TransportErrorsAndProdProfileTest` |
| 09 | Webhook HMAC & anti-replay | N/A | N/A (Documented) | Section 4 policy above (no inbound webhooks in codebase) |
| 10 | No stack traces / internals / Swagger / Actuator env in errors | PARTIAL | VERIFIED | `GlobalExceptionHandler`, `application-prod.properties`, `ProdProfileSecurityTest`, `TransportErrorsAndProdProfileTest` |
| 11 | Dependency & SAST audit | MISSING | VERIFIED (NPM + CI gates) | `npm audit --omit=dev --audit-level=high` (`0` issues), `backend/pom.xml`, `.github/dependabot.yml`, `.github/workflows/ci.yml` |
| 12 | Admin routes protected (server lazy chunk, step-up, rate limit) | PARTIAL | VERIFIED | `@PreAuthorize`, lazy admin chunks, `AdminStepUpService`, `IDORMatrixIntegrationTest`, `stage1Security.test.jsx` |
| 13 | Expiring single-use hashed reset & verification links | PARTIAL | VERIFIED | `PasswordResetService`, `EmailVerificationService`, `#token=`, `strict-origin-when-cross-origin` global / `no-referrer` on reset & verify, `PasswordResetSecurityTest` |
| 14 | 2FA (Admin in-app TOTP + recovery codes; provider 2FA manual) | MISSING | VERIFIED (App TOTP); MANUAL (GitHub/Vercel/Host) | `V63`, `AdminTotpService`, `AdminTotpServiceTest`, `AdminTotpIntegrationTest`, `stage3Totp.test.jsx`, `DEPLOYMENT.md` |
| 15 | Daily backups with tested restore | MISSING | VERIFIED | `scripts/backup.ps1`, `scripts/restore-test.ps1`, `docs/BACKUP_RESTORE.md` |
