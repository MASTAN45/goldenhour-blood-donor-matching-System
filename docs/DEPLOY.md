# GoldenHour Deployment Guide

> **Zero-surprise deployment runbook for GoldenHour blood donor network**

## Prerequisites

- [ ] MySQL 8.0+ database (Aiven, TiDB Cloud, Railway, or other managed provider - verify current terms in provider dashboard)
- [ ] Brevo (Sendinblue) account with API key
- [ ] Render.com account (backend hosting)
- [ ] Vercel account (frontend hosting)
- [ ] Generated secrets (see Section 2)

## 1. Generate Secrets

Generate secure random secrets for production:

```bash
# JWT_SECRET (256+ bits, 32+ bytes hex)
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"

# APP_SECRET_KEY (256+ bits, 32+ bytes hex)
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"

# ADMIN_TOTP_ENCRYPTION_KEY (256 bits exactly, 32 bytes hex)
node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"

# ADMIN_INITIAL_PASSWORD (12+ characters, mix of upper/lower/digits/symbols)
node -e "console.log(require('crypto').randomBytes(16).toString('base64'))"
```

**CRITICAL**: Save these in a password manager. NEVER commit them to git.

## 2. Deploy Backend (Render)

### 2.1 Connect Repository
1. Go to https://render.com/dashboard
2. Click **New** → **Web Service**
3. Connect your GitHub repository
4. Select `main` branch

### 2.2 Configure Service
- **Name**: `<your-service-name>` (e.g., goldenhour-backend)
- **Region**: US East (Oregon, Ohio, or closest US region)
- **Branch**: `main`
- **Root Directory**: Leave empty (render.yaml handles this)
- **Environment**: Docker
- **Plan**: Free (or Starter for production)

### 2.3 Set Environment Variables

Render will read `render.yaml`, but you must set values for `sync: false` variables in the dashboard:

#### Database (from your MySQL provider)
```
DB_HOST=your-mysql-host.example.com
DB_PORT=3306
DB_NAME=goldenhour
DB_USER=goldenhour_app
DB_PASSWORD=<from-your-mysql-provider>
```

#### Security (from Section 1)
```
JWT_SECRET=<generated-hex-64-chars>
APP_SECRET_KEY=<generated-hex-64-chars>
ADMIN_TOTP_ENCRYPTION_KEY=<generated-hex-64-chars>
```

#### Email (from Brevo dashboard)
```
BREVO_API_KEY=xkeysib-<your-brevo-api-key>
MAIL_FROM_EMAIL=noreply@yourdomain.com
```

#### Admin Account (first-time setup)
```
ADMIN_EMAIL=admin@yourdomain.com
ADMIN_INITIAL_PASSWORD=<generated-strong-password>
```

#### Frontend URL (placeholder, update after Vercel deployment)
```
FRONTEND_URL=https://goldenhour.vercel.app
CORS_ALLOWED_ORIGINS=https://goldenhour.vercel.app
```

#### AI Chat (Gemini) - Backend calls API directly
```
GEMINI_API_KEY=<your-gemini-api-key>
GEMINI_MODEL=gemini-1.5-flash
```

#### Feature Flags (Production defaults)
```
SEED_ENABLED=false
DEMO_LOGINS_ENABLED=false
HOSPITAL_AUTO_VERIFY=false
```

#### Optional - Cloudflare Turnstile
```
TURNSTILE_ENABLED=true
TURNSTILE_SECRET_KEY=<your-turnstile-secret>
```

**Required Render Variables Summary:**
DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD, JWT_SECRET, APP_SECRET_KEY, ADMIN_TOTP_ENCRYPTION_KEY, BREVO_API_KEY, MAIL_FROM_EMAIL, ADMIN_EMAIL, ADMIN_INITIAL_PASSWORD, FRONTEND_URL, CORS_ALLOWED_ORIGINS, GEMINI_API_KEY, GEMINI_MODEL

**Required Feature Flags:**
SEED_ENABLED=false, DEMO_LOGINS_ENABLED=false, HOSPITAL_AUTO_VERIFY=false

### 2.4 Deploy
1. Click **Create Web Service**
2. Wait for Docker build (5-8 minutes first time)
3. Check logs for "Started LifelinkApplication" message
4. Verify health: `https://<your-service>.onrender.com/actuator/health` returns `{"status":"UP"}`

### 2.5 Verify Database Migrations
Check logs for Flyway migration count. Should see:
```
Flyway: Successfully applied X migrations
```

### 2.6 Verify Admin Account
Admin account is created on first startup if `ADMIN_EMAIL` and `ADMIN_INITIAL_PASSWORD` are set.
Check logs for:
```
Bootstrap admin created: admin@yourdomain.com
```

## 3. Deploy Frontend (Vercel)

### 3.1 Connect Repository
1. Go to https://vercel.com/new
2. Import your GitHub repository
3. Select `main` branch

### 3.2 Configure Project
- **Framework Preset**: Vite
- **Root Directory**: `frontend`
- **Build Command**: `npm run build` (Vercel auto-detects)
- **Output Directory**: `dist`
- **Install Command**: `npm ci`

### 3.3 Set Environment Variables

#### Required
```
VITE_API_URL=https://<your-service>.onrender.com/api/v1
```

#### Optional - WebSocket
```
VITE_WS_URL=wss://<your-service>.onrender.com/ws
```

#### Optional - Maps (MapTiler)
```
VITE_MAP_PROVIDER=maptiler
VITE_MAP_API_KEY=<your-maptiler-key>
VITE_MAP_STYLE=streets-v2
```

#### Optional - Cloudflare Turnstile
```
VITE_TURNSTILE_SITE_KEY=<your-turnstile-site-key>
```

### 3.4 Deploy
1. Click **Deploy**
2. Wait for build (2-3 minutes)
3. Verify deployment at your Vercel URL (e.g., `https://goldenhour.vercel.app`)

### 3.5 Update Backend CORS
1. Return to Render dashboard → <your-service> → Environment
2. Update `FRONTEND_URL` and `CORS_ALLOWED_ORIGINS` with your actual Vercel URL:
   ```
   FRONTEND_URL=https://goldenhour.vercel.app
   CORS_ALLOWED_ORIGINS=https://goldenhour.vercel.app
   ```
3. Click **Save Changes** (triggers redeploy)

## 4. Post-Deployment Verification

### 4.1 Backend Health
```bash
curl https://<your-service>.onrender.com/actuator/health
# Expected: {"status":"UP"}
```

### 4.2 Frontend Loads
1. Open `https://goldenhour.vercel.app` in browser
2. Verify homepage loads
3. Check browser console for errors (should be none)

### 4.3 Admin Login
1. Navigate to `/login`
2. Login with `ADMIN_EMAIL` and `ADMIN_INITIAL_PASSWORD`
3. If 2FA is enabled, complete TOTP setup
4. Verify admin dashboard loads

### 4.4 Email Sending (Optional Test)
1. Login as admin
2. Navigate to Admin → Email Health
3. Click "Send Test Email"
4. Check inbox for test email

### 4.5 Database Connection
Check Render logs for active connections. No errors should appear.

## 5. Custom Domain Setup (Optional)

### Backend (Render)
1. Render dashboard → <your-service> → Settings → Custom Domain
2. Add your domain (e.g., `api.goldenhour.org`)
3. Update DNS with CNAME record
4. Update frontend `VITE_API_URL` to new domain
5. Update backend `FRONTEND_URL` and `CORS_ALLOWED_ORIGINS`

### Frontend (Vercel)
1. Vercel dashboard → goldenhour → Settings → Domains
2. Add your domain (e.g., `goldenhour.org`)
3. Update DNS with records provided by Vercel
4. Update backend `FRONTEND_URL` and `CORS_ALLOWED_ORIGINS`

## 6. Monitoring & Maintenance

### Database Backups
- **Managed MySQL**: Verify backup policies in provider dashboard
- **Aiven**: Configure backup retention in console
- **Railway**: Manual exports or paid backup plans

### Email Budget
- Brevo free tier: 300 emails/day
- App default: 250 emails/day (buffer for safety)
- Monitor in Admin → Email Health

### Render Free Tier Limitations
- Spins down after 15 min inactivity
- First request after spin-down takes 30-60 seconds
- Upgrade to Starter ($7/mo) for always-on

### Logs
- **Render**: Dashboard → Logs (live tail)
- **Vercel**: Dashboard → Deployments → [deployment] → Functions (errors only)

## 7. Rollback Procedure

### Backend Rollback
1. Render dashboard → <your-service> → Manual Deploy
2. Select previous successful build
3. Deploy

### Frontend Rollback
1. Vercel dashboard → goldenhour → Deployments
2. Find previous working deployment
3. Click "..." → Redeploy

## 8. Troubleshooting

### "Could not resolve placeholder 'JWT_SECRET'"
- **Cause**: Missing environment variable
- **Fix**: Add `JWT_SECRET` in Render dashboard, redeploy

### Frontend loads but API calls fail (CORS)
- **Cause**: `CORS_ALLOWED_ORIGINS` doesn't match frontend URL
- **Fix**: Update backend env var, redeploy

### "Flyway validation failed"
- **Cause**: Manual database changes conflict with migrations
- **Fix**: Restore database from backup or manually fix schema

### Admin can't login (password rejected)
- **Cause**: Password changed in database, or wrong email
- **Fix**: Check logs for "Bootstrap admin created", verify email matches

### Email not sending
- **Cause**: Invalid Brevo API key or sender email not verified
- **Fix**: Verify API key in Brevo dashboard, verify sender domain

## 9. Security Checklist

- [ ] All secrets use cryptographically random values (not "admin123")
- [ ] `JWT_SECRET` is 256+ bits (64+ hex chars)
- [ ] `APP_SECRET_KEY` is 256+ bits (64+ hex chars)
- [ ] `ADMIN_TOTP_ENCRYPTION_KEY` is exactly 256 bits (64 hex chars)
- [ ] `ADMIN_INITIAL_PASSWORD` is 12+ characters with complexity
- [ ] Secrets are stored in password manager, never in git
- [ ] HTTPS enforced (Render and Vercel do this automatically)
- [ ] CORS restricted to frontend domain only
- [ ] Swagger disabled in production (verify in logs: no `/swagger-ui`)
- [ ] Database SSL enabled (`DB_SSL=true`)
- [ ] CSP headers configured in `vercel.json`

## 10. First-Time Actions After Deployment

1. **Login as admin** with `ADMIN_EMAIL` and `ADMIN_INITIAL_PASSWORD`
2. **Enable 2FA** in Admin → Security Settings (highly recommended)
3. **Change admin password** from generated one to memorable strong password
4. **Send test email** to verify Brevo integration
5. **Verify/reject test hospitals** (if any exist from seeded data)
6. **Review email daily budget** in Admin → Email Health
7. **Test donor registration** with real email
8. **Test hospital registration** and approval workflow
9. **Create first real blood request** (as hospital)
10. **Verify donor receives alert** (check email and notifications)

---

**Need Help?**
- Review `docs/ENVIRONMENT.md` for all environment variables
- Check Render/Vercel logs for detailed error messages
- Verify `render.yaml` matches your configuration

**Last Updated**: 2026-12-13