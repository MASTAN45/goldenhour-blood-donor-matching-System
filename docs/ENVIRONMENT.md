# Environment Variables Reference

This document lists ALL environment variables used by GoldenHour backend and frontend.

## Backend (Spring Boot)

### Required in Production

| Variable | Purpose | Secret? | Default (Dev) | Used By |
|----------|---------|---------|---------------|---------|
| `DB_HOST` | MySQL database host | No | localhost | Spring DataSource |
| `DB_PORT` | MySQL database port | No | 3306 | Spring DataSource |
| `DB_NAME` | MySQL database name | No | lifelink | Spring DataSource |
| `DB_USER` | MySQL username | No | lifelink | Spring DataSource |
| `DB_PASSWORD` | MySQL password | **Yes** | LifeLink@123 | Spring DataSource |
| `JWT_SECRET` | JWT signing key (min 256 bits) | **Yes** | (dev default) | JWT token generation |
| `FRONTEND_URL` | Frontend base URL for email links | No | http://localhost:5173 | Email templates, CORS |
| `CORS_ALLOWED_ORIGINS` | Comma-separated CORS origins | No | (from FRONTEND_URL) | Spring Security |
| `BREVO_API_KEY` | Brevo (Sendinblue) API key | **Yes** | (none) | Email sending |
| `MAIL_FROM_EMAIL` | Sender email address | No | noreply@goldenhour.local | Email headers |
| `APP_SECRET_KEY` | Unsubscribe token signing (min 32 chars) | **Yes** | (dev default) | Email unsubscribe |
| `ADMIN_TOTP_ENCRYPTION_KEY` | Admin 2FA secret encryption | **Yes** | (none) | Admin TOTP |

### Optional in Production

| Variable | Purpose | Secret? | Default (Prod) | Used By |
|----------|---------|---------|---------------|---------|
| `PORT` | Server port | No | 8080 | Spring Boot |
| `DB_SSL` | Enable MySQL SSL | No | true | Spring DataSource |
| `JWT_EXPIRATION_MS` | Access token TTL (ms) | No | 1800000 (30 min) | JWT service |
| `JWT_REFRESH_EXPIRATION_MS` | Refresh token TTL (ms) | No | 2592000000 (30 days) | JWT service |
| `MAIL_FROM_NAME` | Sender display name | No | GoldenHour | Email headers |
| `EMAIL_DAILY_BUDGET` | Max emails per day | No | 250 | Email outbox processor |
| `ADMIN_EMAIL` | Bootstrap admin email | No | (none) | AdminBootstrap |
| `ADMIN_INITIAL_PASSWORD` | Bootstrap admin password (min 12 chars) | **Yes** | (none) | AdminBootstrap |
| `GEMINI_API_KEY` | Gemini AI API key for chat | **Yes** | (none) | Jaanu assistant |
| `GEMINI_MODEL` | Gemini model name | No | gemini-1.5-flash | Jaanu assistant |
| `TEST_EMAIL_TO` | Override recipient for test emails | No | (none) | Admin email test |
| `TURNSTILE_ENABLED` | Enable Cloudflare Turnstile | No | false | Security |
| `TURNSTILE_SECRET_KEY` | Turnstile secret key | **Yes** | (none) | Security |
| `DONOR_EMAIL_DOMAINS` | Allowed donor email domains (comma-separated) | No | gmail.com | Donor registration |
| `APP_SUPPORT_EMAIL` | Support contact email | No | support@goldenhour.org | Error messages |

### Dev/Test Only (Not Used in Prod)

| Variable | Purpose | Default (Dev) |
|----------|---------|---------------|
| `SEED_ENABLED` | Load demo data on startup | true (dev), false (prod) |
| `DEMO_LOGINS_ENABLED` | Show demo login shortcuts | false |
| `HOSPITAL_AUTO_VERIFY` | Auto-approve hospitals | false |
| `GEO_USER_AGENT` | Geocoding API user agent | GoldenHour/1.0 |

## Frontend (Vite + React)

### Required in Production

| Variable | Purpose | Secret? | Default (Dev) | Used By |
|----------|---------|---------|---------------|---------|
| `VITE_API_URL` | Backend API base URL | No | /api/v1 | api.js, all API calls |

### Optional in Production

| Variable | Purpose | Secret? | Default | Used By |
|----------|---------|---------|---------|---------|
| `VITE_WS_URL` | WebSocket URL for real-time updates | No | (auto from location) | realtime.js |
| `VITE_SHOW_DEMO_LOGINS` | Show demo login shortcuts | No | (none) | Footer.jsx |
| `VITE_TURNSTILE_SITE_KEY` | Cloudflare Turnstile site key | No | (none) | Turnstile component |
| `VITE_MAP_PROVIDER` | Map provider (maptiler\|mapbox\|osm) | No | (none) | Map config |
| `VITE_MAP_API_KEY` | Map provider API key | No | (none) | MapLibreGL |
| `VITE_MAP_STYLE` | Map style URL or ID | No | (none) | Map config |
| `VITE_MAP_TILE_URL` | Custom tile server URL | No | (none) | Map config |
| `VITE_MAP_FALLBACK_TILE_URL` | Fallback tile server URL | No | (none) | Map config |
| `VITE_MAP_SUBDOMAINS` | Tile server subdomains | No | (none) | Map config |
| `VITE_MAP_MAX_ZOOM` | Maximum zoom level | No | 18 | Map config |
| `VITE_MAP_ATTRIBUTION` | Map attribution text | No | (auto) | Map config |

## Configuration Notes

### Time Zone
- **Database Connection** (prod): `serverTimezone=UTC` (store in UTC)
- **Hibernate JDBC**: `time_zone=Asia/Kolkata` (IST for queries)
- **Jackson (JSON)**: `time-zone=Asia/Kolkata` (IST for API responses)
- **Rationale**: Store timestamps in UTC, display in Indian Standard Time

### CORS
- Production: `CORS_ALLOWED_ORIGINS` must match `FRONTEND_URL`
- Dev: Allows localhost:5173

### Email Links
- All email templates use `app.base-url` property (mapped from `FRONTEND_URL`)
- Verification links: `{FRONTEND_URL}/verify-email#token=...`
- Password reset: `{FRONTEND_URL}/reset-password#token=...`
- Unsubscribe: `{FRONTEND_URL}/unsubscribe?token=...`

### Security
- **Swagger**: Disabled in prod (`springdoc.swagger-ui.enabled=false`)
- **Demo Data**: Never loaded in prod (`lifelink.seed.enabled=false`)
- **Demo Logins**: Disabled in prod (`lifelink.demo-logins.enabled=false`)

### Secrets - DO NOT COMMIT
Never commit these in plain text:
- `DB_PASSWORD`
- `JWT_SECRET` (min 256 bits)
- `BREVO_API_KEY`
- `APP_SECRET_KEY` (min 32 characters)
- `ADMIN_TOTP_ENCRYPTION_KEY`
- `ADMIN_INITIAL_PASSWORD` (min 12 characters)
- `GEMINI_API_KEY`
- `TURNSTILE_SECRET_KEY`

### Render.yaml Validation
All required backend variables are present in `render.yaml` with `sync: false` (manual entry in dashboard).

### Frontend Build Validation
**CURRENT ISSUE**: `frontend/src/lib/api.js` line 3 has fallback `|| '/api/v1'`
- Build succeeds even without `VITE_API_URL`
- **Fix required**: Build must fail with clear error if `VITE_API_URL` is unset
