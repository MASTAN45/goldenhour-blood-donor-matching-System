# Production Deployment Guide — GoldenHour

## Architecture Overview
- **Frontend (`frontend/`)**: React + Vite SPA deployed to **Vercel** (`https://app.<domain>`). Configured with strict CSP, HSTS, `frame-ancestors 'none'`, `Referrer-Policy: no-referrer`, and `Permissions-Policy: geolocation=(self)` in [vercel.json](../frontend/vercel.json).
- **Backend (`backend/`)**: Spring Boot 3.2 container built via multi-stage non-root [Dockerfile](../backend/Dockerfile) and deployed on **Render / Railway / Cloud Run** (`SPRING_PROFILES_ACTIVE=prod`).
- **Database**: Managed **MySQL 8.0 / 8.4** with mandatory TLS (`REQUIRE SSL`) and two separate accounts provisioned via [mysql-least-privilege.sql](../scripts/mysql-least-privilege.sql):
  - `goldenhour_migrator` (DDL privileges, used only by Flyway at deploy time via `FLYWAY_USER` / `FLYWAY_PASSWORD`).
  - `goldenhour_app` (DML-only `SELECT, INSERT, UPDATE, DELETE` at runtime via `DB_USERNAME` / `DB_PASSWORD`).

## 1. Managed MySQL Setup
1. Enable **Require SSL/TLS** and restrict network ingress to backend static/private egress IPs only (never `0.0.0.0/0` without mutual TLS/private VPC).
2. Create schema `goldenhour` (`utf8mb4_unicode_ci`) and run [mysql-least-privilege.sql](../scripts/mysql-least-privilege.sql) substituting real 32+ char passwords.
3. Supply `DB_URL` with mandatory TLS flags:
   `jdbc:mysql://<host>:3306/goldenhour?useSSL=true&requireSSL=true&verifyServerCertificate=true&serverTimezone=Asia/Kolkata`
4. Enable automated daily snapshots + PITR binlog backups (see [BACKUP_RESTORE.md](BACKUP_RESTORE.md)).

## 2. Backend Container Deployment (`backend/Dockerfile`)
1. Point Render/container service to `backend/Dockerfile` (`root directory: backend`).
2. Set Health Check path to `/actuator/health` (only `/actuator/health` is exposed in `prod`, with `show-details=never`).
3. Configure **all required production environment variables** (refer to [backend/.env.example](../backend/.env.example)):
   - `SPRING_PROFILES_ACTIVE=prod`
   - `DB_URL`, `DB_USERNAME=goldenhour_app`, `DB_PASSWORD`
   - `FLYWAY_USER=goldenhour_migrator`, `FLYWAY_PASSWORD` (note `spring.flyway.clean-disabled=true` is locked in `prod`)
   - `JWT_SECRET` (>= 32 random bytes; HS256; never reuse dev default)
   - `JWT_EXPIRATION_MS=900000` (enforced 15–30 minutes in prod)
   - `APP_SECRET_KEY` (>= 32 random bytes, unsubscribe/link HMAC)
   - `ADMIN_TOTP_ENCRYPTION_KEY` (>= 32 random bytes, AES-256-GCM encryption for Admin 2FA secrets)
   - `CORS_ORIGINS=https://app.<domain>` (exact HTTPS origins only; zero wildcards or localhost)
   - `APP_BASE_URL=https://app.<domain>`
   - `EMAIL_PROVIDER=brevo`, `BREVO_API_KEY`, `MAIL_FROM_EMAIL`, `EMAIL_FROM`, `MAIL_FROM_NAME`
   - `TURNSTILE_ENABLED=true`, `TURNSTILE_SECRET_KEY`
   - `SEED_ENABLED=false`, `DEMO_LOGINS_ENABLED=false`, `HOSPITAL_AUTO_VERIFY=false`
4. `ProductionStartupGuard` refuses container boot if any of the rules above are violated.

## 3. Frontend Deployment (Vercel)
1. Set Project Root Directory to `frontend`.
2. Build Command: `npm run build` (`vite build && node scripts/scan-secrets.js`).
3. Set ONLY the 4 allowed `VITE_*` variables:
   - `VITE_API_URL=https://api.<domain>/api/v1` (build fails if not `https://`)
   - `VITE_WS_URL=wss://api.<domain>/ws` (build fails if not `wss://`)
   - `VITE_TURNSTILE_SITE_KEY=<public-site-key>`
   - `VITE_SHOW_DEMO_LOGINS=false`
4. Verify CSP `connect-src` in `frontend/vercel.json` lists your exact `https://api.<domain>` and `wss://api.<domain>` origins (not generic localhost) before cutting DNS.

## 4. Email & Bot Protection DNS/Provider Setup
- **Brevo**: Authenticate your sender domain with SPF, DKIM, and DMARC (`p=quarantine` or `p=reject`) before setting `MAIL_FROM_EMAIL`.
- **Cloudflare Turnstile**: Restrict the site-key hostname list strictly to your production frontend domain(s).

## 5. Account Security & Manual Operations Checklist (Before Go-Live)
- [ ] Enable **Hardware Key / Authenticator 2FA** on GitHub organization & contributor accounts.
- [ ] Enable **Branch Protection** on `main`: require PR reviews, passing CI (`secrets-scan`, `backend`, `frontend`, `dependency-audit`, `codeql`), and no force-pushes.
- [ ] Enable **2FA** on Vercel, Render, Cloudflare, Brevo, and cloud database provider accounts.
- [ ] Enroll every **GoldenHour Admin account** in TOTP 2FA via `/admin/account` -> *Two-Factor Authentication* immediately after initial login and store recovery codes offline.
- [ ] Run `.\scripts\predeploy-check.ps1` cleanly before tagging a release.
