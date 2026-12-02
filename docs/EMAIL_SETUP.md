# Email Configuration — GoldenHour

## How emails work

GoldenHour uses a **transactional outbox pattern**:

1. When a blood request is created, `MatchingService` notifies matching donors and calls `RequestAlertEmailService.createAlertsForRequest()`.
2. That service inserts rows into the `email_outbox` table (status = `PENDING`).
3. `EmailOutboxProcessor` polls the outbox every 15 seconds and sends pending emails via the configured provider.
4. Each row records `attempts`, `last_error`, `provider_message_id`, and `sent_at`, so failures are visible.

## Environment variables

Set these in your shell, `.env` file, or hosting platform's secret manager. **Never commit real values**.

| Variable | Required | Default | Description |
|---|---|---|---|
| `EMAIL_PROVIDER` | No | `log` | `log` = only log emails (dev/test), `brevo` = send via Brevo |
| `BREVO_API_KEY` | Only when `EMAIL_PROVIDER=brevo` | — | Brevo API key (starts with `xkeysib-`) |
| `EMAIL_FROM` | No | `noreply@goldenhour.local` | Sender email (must be verified in Brevo) |
| `EMAIL_FROM_NAME` | No | `GoldenHour` | Sender display name |
| `APP_BASE_URL` | No | `http://localhost:5173` | Full base URL for links in emails (e.g. `https://goldenhour.in`) |
| `EMAIL_DAILY_BUDGET` | No | `250` | Maximum emails sent per day (Brevo free tier: 300/day, set to 250 to be safe) |

## Setting up Brevo (free tier)

1. Create an account at [brevo.com](https://brevo.com).
2. Go to **Settings → API Keys → Create a new API key** (name: `GoldenHour`).
3. Copy the key — it will start with `xkeysib-`.
4. Under **Senders & Domains → Senders**, add and verify the email address you'll use as `EMAIL_FROM`.
5. Set environment variables:
   ```
   EMAIL_PROVIDER=brevo
   BREVO_API_KEY=xkeysib-...
   EMAIL_FROM=noreply@yourdomain.com
   EMAIL_FROM_NAME=GoldenHour
   APP_BASE_URL=https://yourdomain.com
   ```
6. Restart the backend. Check logs for `[BREVO] Sent to=...` confirmations.

## Development mode (default)

When `EMAIL_PROVIDER=log` (or not set), no emails are sent. Instead, each email is logged at `INFO` level:

```
[EMAIL-LOG] TO=donor@example.com SUBJECT=[Urgent] O+ blood needed at Apollo Hospital BODY_LENGTH=1423
```

This is safe for development and automated tests.

## Monitoring

Check the `email_outbox` table to see all email records:

```sql
SELECT id, email_type, status, attempts, last_error, created_at, sent_at
FROM email_outbox
ORDER BY created_at DESC
LIMIT 50;
```

- `PENDING` — waiting to be sent (next processor run picks it up)
- `SENT` — delivered to the provider
- `FAILED` — 5 consecutive failures (see `last_error` for the reason)
- `SKIPPED` — recipient opted out or alerts disabled

## Privacy rules

- No patient name appears in emails.
- No patient phone number appears in emails.
- No diagnosis or clinical information appears in emails.
- Hospital name and city are shown (this is public registration information).
- Blood group and units needed are shown.
- Every email includes an unsubscribe link.
- Donors who unsubscribe are never emailed again.

## Daily Budget Intelligence (Prompt 5B)

GoldenHour implements a strict daily email budget tracker (`email_daily_budget` table):
- **Safe Daily Cap**: Defaults to 250 emails/day (well within Brevo's 300/day free limit).
- **Hard Enforcement**: When the daily budget is reached (`sent_count >= daily_limit`), no further non-critical emails are sent until the next day (00:00 IST).
- **Priority Queue**: Pending emails are processed by priority:
  1. `CRITICAL` requests and transactional emails (`PASSWORD_RESET_REQUEST`, `PASSWORD_CHANGED`)
  2. `URGENT` requests
  3. `ROUTINE` requests and non-urgent notifications
- **Exponential Backoff**: Transient delivery failures retry with quadratic delays up to 5 attempts before marking as `FAILED`.
- **Live Admin Dashboard**: Real-time status at `/admin/email` showing sent count, remaining budget, daily limit, and reserved quota.

## Professional Medical-Grade Email Templates

All email templates in `EmailTemplateService` adhere to strict standards:
- Table-based 600px maximum width layout with inline CSS
- Dark theme compatible, calm styling (`#1a1a2e` background, `#16213e` cards, `#B8860B` gold accents)
- **No emojis and no exclamation marks** anywhere in subject lines or body text
- Every HTML email has a plain-text twin for accessibility and high deliverability
- Clear hospital and blood group context without exposing sensitive donor or patient PII

## Password Reset Flow (Prompt 5C & 5F)

1. **Request Reset**: Donor, hospital, or admin requests reset at `/forgot-password` (`POST /api/v1/auth/forgot-password` or `/api/v1/auth/password/forgot`).
2. **Anti-Enumeration & Privacy**: Always returns HTTP 202 Accepted regardless of whether the email exists, is disabled, or rate-limited.
3. **Password Reset Audit Trail**: To inspect delivery outcomes without violating user privacy, every request logs an audit entry to `password_reset_audits` with reason codes:
   - `QUEUED`: Account verified, token generated, email successfully queued in `email_outbox` for delivery.
   - `NO_ACCOUNT`: No user account found (case-insensitive, trimmed lookup).
   - `ACCOUNT_DISABLED`: User account exists but is suspended or disabled.
   - `RATE_LIMITED_EMAIL`: Hit 3 requests/hour limit or 2-minute cooldown window.
   - `RATE_LIMITED_IP`: Hit 10 requests/hour limit from the caller's IP address.
   - `DAILY_CAP`: Reached global limit of 40 password reset requests per day.
   - `BUDGET_EXHAUSTED`: Daily email budget reached safe cap (250/day).
   - `TEST_DOMAIN`: Recipient belongs to a reserved test domain (`.test`, `.example`, `.invalid`, `.localhost`); marked `SKIPPED` in outbox without consuming budget.
   Admins can review recent reset attempts and reason codes at `/admin/email`.
4. **Secure Tokens**: Cryptographically secure 32-byte tokens hashed with SHA-256 in `password_reset_tokens`.
5. **Rate Limiting**:
   - Max 3 requests per email per hour
   - 2-minute cooldown between requests
   - Max 10 requests per IP per hour
   - Max 40 requests globally per day
6. **Token Delivery**: Queued as top-priority `PASSWORD_RESET_REQUEST` email with 1-hour expiry. A unique key on earlier reset rows never blocks subsequent requests.
7. **Form & Verification**:
   - `/reset-password?token=...` automatically strips the token from the browser address bar (`replaceState`) to prevent leakage via Referer headers.
   - Live token validation via `POST /api/v1/auth/password/validate-token`.
   - Real-time password strength checklist (length >= 8, uppercase, lowercase, number, special char).
8. **Execution**: `POST /api/v1/auth/password/reset` updates BCrypt password hash, consumes the token, invalidates all existing refresh tokens, and queues a `PASSWORD_CHANGED` confirmation email.

## How to verify in production

1. Start the backend with `EMAIL_PROVIDER=log`. Create a blood request. Check logs for `[EMAIL-LOG] TO=...`.
2. Switch to `EMAIL_PROVIDER=brevo` with a valid `BREVO_API_KEY` and `EMAIL_FROM` (verified in Brevo).
3. Use `POST /api/v1/admin/email/test` from the admin console (`/admin/email`) to send a test email to your own address.
4. Check `/admin/email/outbox` and `/admin/email/budget` for counts and any failures.
5. The startup log line (`[EMAIL] Email sender: BREVO | from-domain=...`) confirms the sender is active.

## Startup Logging and Self-Check

On application startup, `EmailSenderService` outputs exactly one diagnostic line for email sender readiness:
- When configured for Brevo:
  `Email sender: BREVO (key present, sender domain <domain>)`
  followed by a single startup self-check calling `GET https://api.brevo.com/v3/account` (5-second timeout) logging `key valid` or the refusal reason in plain words. The key is never logged.
- When operating in LOG mode:
  `Email sender: LOG (missing: <comma-separated variable names>)`

---

## End-to-End Test and Database Helper Scripts (Prompt 5H)

### 1. `scripts/email-e2e.ps1` (PowerShell)
Executes a complete end-to-end delivery verification against a running backend:
```powershell
.\scripts\email-e2e.ps1 -RecipientEmail "yourname@gmail.com"
```
It runs 5 automated checks:
1. Authenticates as administrator.
2. Checks `/api/v1/admin/email/health` (provider, worker last run, pending count, build time, git commit).
3. Posts a transactional test email to the specified recipient, confirming provider message ID and masked recipient in response.
4. Triggers password reset for the recipient and confirms HTTP 202 anti-enumeration response.
5. Polls `/api/v1/admin/email/outbox` and displays outbox rows with their status and attempt counts.

### 2. `scripts/db.cmd` (Windows Batch)
Launches the MySQL CLI client configured for GoldenHour:
```cmd
.\scripts\db.cmd [database_name]
```
Automatically locates `mysql.exe` at `C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe` (or 8.0) and uses credentials `lifelink` / `LifeLink@123`.

---

## Troubleshooting Table

| Symptom / Error | Root Cause | Diagnosis | Fix |
|---|---|---|---|
| Sender stuck in `LOG` mode | `.env` file not loaded, or missing required environment variables | Startup logs `Email sender: LOG (missing: ...)` or `/admin/email` shows missing variables | Ensure `.env` is located in repository root or `backend/` folder. Verify `BREVO_API_KEY` and `MAIL_FROM_EMAIL` (or `EMAIL_FROM`) are populated. |
| Test email ignored typed recipient, fell back to `admin@lifelink.test` | Old bytecode running without `@RequestBody` or controller fell back to `user.email()` | Brevo log showed recipient `admin@lifelink.test` | Strict DTO `TestEmailRequest` with `@NotBlank @Email` and aliases `to`, `recipient`, `email`. Zero fallback to caller address. Test domains rejected with HTTP 400. Build time and git commit exposed in `/admin/email/health` to detect stale processes. |
| Competing workers and non-transactional alert checks | Two competing workers (`EmailOutboxProcessor` and `EmailSenderService`) processed outbox; welcome and reset emails were skipped if alerts disabled | Outbox rows marked `SKIPPED` with `Alerts disabled or unsubscribed` | Canonical worker unified in `EmailOutboxProcessor`. Scheduled runner removed from `EmailSenderService`. Transactional emails (`DONOR_WELCOME`, `HOSPITAL_WELCOME`, `HOSPITAL_APPROVED`, `HOSPITAL_REJECTED`, `HOSPITAL_SUSPENDED`, `PASSWORD_RESET_REQUEST`, `PASSWORD_CHANGED`) are never skipped for alert preferences. |
| Blood request alerts dropped for new donors | `RequestAlertEmailService` checked `isEmailVerified()` (false for new donors) and silently dropped with `continue` | Zero blood request alerts in Brevo log; outbox had no records | Unverified check removed from emergency alerts; all ineligibility or cap failures now write an explicit outbox row with `status=SKIPPED` and `lastError="NOT_ELIGIBLE: ..."` or `"RATE_LIMITED: ..."`. |
| Hospital registration never sent welcome email | `AuthService.registerHospital` lacked outbox insertion | Brevo log had zero hospital welcome emails | `EmailType.HOSPITAL_WELCOME` added; `registerHospital` enqueues outbox record upon registration. |
| Hospital suspension never notified hospital | `AdminService.suspendHospital` lacked outbox insertion | Brevo log had zero suspension emails | `EmailType.HOSPITAL_SUSPENDED` queued upon admin suspension. |
| Unknown JSON properties silently accepted | Jackson lenient deserialization allowed typoed payloads to pass unnoticed | Request DTOs silently discarded misnamed fields | Enabled `spring.jackson.deserialization.fail-on-unknown-properties=true` across `application.properties` and tests. Added `StrictDeserializationTest`. |
| `MAIL_FROM_EMAIL` vs `EMAIL_FROM` discrepancy | Variable name naming difference between `.env` and `application.properties` | App falls back to `noreply@goldenhour.local` | Both `EMAIL_FROM` and `MAIL_FROM_EMAIL` are automatically supported. Specify either in `.env`. |
| `.env` file not found when running from root vs `backend/` | Working directory differs (`.` vs `backend/`) | Spring Boot looks only in default `user.dir` | `application.properties` includes `spring.config.import=optional:file:../.env[.properties],optional:file:backend/.env[.properties],optional:file:.env[.properties]`, covering all launch paths. |
| Brevo self-check reports `unauthorized - invalid or revoked API key` | API key is incorrect, expired, or truncated | Startup logs `refusal reason: unauthorized - invalid or revoked API key` | Generate a new API key in Brevo: **Settings → API Keys → Generate new key** (starts with `xkeysib-`). Update `BREVO_API_KEY` in `.env`. |
| Brevo self-check reports `connection timed out (5s)` | Outbound network connectivity blocked or slow proxy | Startup logs `refusal reason: connection timed out (5s)` | Check firewall/proxy rules to allow outbound HTTPS requests to `api.brevo.com:443`. |
| Test email fails with HTTP 400 `Sender not found` | `EMAIL_FROM` / `MAIL_FROM_EMAIL` is not verified in Brevo | Admin test email returns `FAILED` with Brevo 400 error | In Brevo console, navigate to **Senders & Domains → Senders**, add your email address, and click the confirmation link sent to your inbox. |
| Daily limit reached (`sent_count >= daily_limit`) | Brevo free tier limit reached | `/admin/email` shows 100% usage bar and alerts `Budget is nearly exhausted` | Wait for daily budget reset at 00:00 UTC/IST, or adjust `EMAIL_DAILY_BUDGET` if on a paid plan. |
| System environment variable overriding `.env` | OS environment variables take precedence over `.env` files | Changes in `.env` do not take effect | System environment variables (`System.getenv()`) strictly take precedence over `.env` by Spring design. Unset or update the OS environment variable. |
| Password reset email not queued / missing from Brevo log | Casing/whitespace in email lookup, UNIQUE constraint collision, or test domain filter | Audit table `/admin/email` shows `NO_ACCOUNT`, `TEST_DOMAIN`, or `RATE_LIMITED_EMAIL` | Email lookup is case-insensitive and trimmed. Consecutive reset requests reuse/update outbox rows safely. Check `/admin/email` audit trail for exact outcome. |
| Admin test email bounces or soft-bounces | Target defaulted to fake address like `admin@lifelink.test` | Brevo transactional log displays soft bounce | The test button now refuses reserved test domains (`.test`, `.example`, `.invalid`, `.localhost`). Provide a real delivery address in the input field or set `TEST_EMAIL_TO` in `.env`. |
| Seeded demo donors consuming daily email budget | Seed donors have demo domains (`.test`, `.example`) and trigger emails | Budget depleted rapidly without real recipient delivery | Reserved test domains are automatically marked `SKIPPED` with reason `TEST_DOMAIN` and bypass sending without decrementing daily budget. |



