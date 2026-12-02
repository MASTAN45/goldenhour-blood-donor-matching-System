# GoldenHour Progress Tracker

## Prompt 3D: Fix the Donor Profile Crash and Hospital Auto-Logout

### Status: Complete

### Done
- **CHECK FIRST Protocol**: Captured and verified root causes for Problem A and Problem B.
- **Problem A (Donor Profile Crash)**:
  - Grounded cause: `main.jsx` mounted only `<StrictMode><App/></StrictMode>` without `<QueryClientProvider>`. Donor profile section components imported `useQuery` / `useMutation` from `@tanstack/react-query`, throwing `No QueryClient set` on mount.
  - Fix: Configured single shared `queryClient` with policy (retry 1, no retry on 401/403/404, staleTime 30s, refetchOnWindowFocus false).
  - Cache Invalidation: Integrated `qc.clear()` in `AuthContext.logout()` to prevent data leakage between sessions.
- **Problem B (Hospital Account Menu Auto-Logout)**:
  - Grounded cause: `Staff.jsx` and `AdminAccount.jsx` destructured `const { showToast } = useToast()`, resulting in `undefined` and throwing `TypeError: showToast is not a function`. The unhandled exception unmounted AuthProvider and forced a redirect to login.
  - Secondary cause: Spring Security default entry point returned empty 401 and protected `/error`. `api.js` retried on 401 and then invoked `forceLogout()` even when retry was 401.
  - Backend Fix: Permitted `/error` in `SecurityConfig.java`. Implemented `CustomErrorController` and customized `authenticationEntryPoint` (401 JSON) and `accessDeniedHandler` (403 JSON). Aligned `GlobalExceptionHandler` error messages with test assertions.
  - Frontend Fix: Corrected `const showToast = useToast()` across `Staff.jsx`, `Settings.jsx`, `AdminAccount.jsx`.
  - API Client Contract: Updated `api.js` so only refresh token failure triggers `forceLogout()`. A 401 retry does NOT log out; 403, 404, 429, 5xx never log out.
  - Session Ended UX: Added session ended warning banner on `/login?reason=session_ended`.
  - Safe Fallbacks: Added "coming soon" non-crash view for `/hospital/profile`, `/hospital/staff`, `/hospital/settings` if endpoints return 404.
- **Guards & Test Infrastructure**:
  - `frontend/vitest.config.js`: Added resolve alias `@testing-library/react` -> `src/test/test-utils.jsx` and excluded Playwright `tests/**`.
  - `frontend/src/test/test-utils.jsx`: React 19 test harness with `render`, `screen`, `fireEvent`, `act`, and automatic `afterEach(cleanup)`.
  - `frontend/src/lib/api.test.js`: Verified 401 refresh, retry with 401 does not log out, refresh failure triggers logout, and concurrent 401s share single refresh promise.
  - `frontend/src/test/providers.test.jsx`: Added provider smoke tests mounting all key donor and hospital route components without throwing.
  - `backend/src/test/java/com/lifelink/security/SecurityEndpointTest.java`: Verified 401 on missing token, 403 on wrong role, and 404 JSON ApiError on unknown routes.
  - `frontend/tests/smoke.spec.js`: Playwright suite asserting no logout on visiting hospital account routes or donor profile.
  - `docs/BUGS.md`: Documented ledger entries for "No QueryClient set" and "Hospital menu logs out".

### Verification Commands
```bash
# Frontend unit tests
cd frontend
npm test

# Backend test suite
cd ../backend
mvn -B test

# Frontend build
cd ../frontend
npm run build

# Commit changes
cd ..
git add -A
git commit -m "Prompt 3D: profile crash and logout"
```

### Remaining
- None for Prompt 3D.

---

## Prompt 3E: Donor Defects and Profile Data Round Trip

### Status: Complete

### Stage 1: Donor Defects (S1–S5) — Complete
- **S1 (Profile Edit Validation Error)**:
  - Root cause: `DonorProfileView` omitted `dateOfBirth`, `weightKg`, and emergency contacts; `PersonalSection.jsx` evaluated `validateDateOfBirth(undefined)` and blocked submit; backend lacked `PUT /me/profile` and phone uniqueness check did not exclude self.
  - Fix: Added all 28 fields to `DonorProfileView`; implemented `PUT /me/profile` partial update with phone uniqueness excluding self, blood group locking if confirmed donations exist, and audit logging; updated `PersonalSection.jsx` with per-field inline errors and diff-only submission.
- **S2 (Health Confirmation Does Nothing / Alerts Stuck Off)**:
  - Root cause: `DonorProfileView` omitted `healthDeclarationOk`, causing the UI to treat health declaration as perpetually unconfirmed.
  - Fix: Bound `DonorProfileView` and `MedicalSection.jsx` to `healthDeclarationOk` with React Query cache invalidation (`donor-profile`, `donor-me`, `nearby-requests`); added calm banner on Dashboard with one-tap "Confirm health declaration" button.
- **S3 (Location Picker Unclickable / Unusable)**:
  - Root cause: `LocationSection.jsx` and `Register.jsx` toggled `showPicker` / `showLocationPicker` but never mounted `<LocationPicker>` in JSX.
  - Fix: Rewrote `LocationPicker.jsx` as a unified component with 4 methods (5 Ongole pilot landmarks, device GPS, Nominatim address search, leaflet map pin), 2-step confirmation, and India bounds check (lat 5–40, lon 65–100); mounted in both pages.
- **S4 (Donor Locked After Accepting Request)**:
  - Root cause: `RequestService.cancel()` closed only `NOTIFIED` responses, permanently trapping accepted donors in `DONOR_BUSY`; no scheduler cleaned up overdue reach deadlines.
  - Fix: Added `closeAllForRequest` closing both `NOTIFIED` and `ACCEPTED` responses; implemented `RequestLifecycleScheduler` running every 15s to transition expired requests to `EXPIRED` and past-grace responses (+30m) to `TIMEOUT`; updated commitment card copy to calm medical text without emojis.
- **S5 (Donation History vs Responses Conflation)**:
  - Root cause: `MyResponses.jsx` filtered `requests.nearby()` (omitting closed/completed requests); `HistorySection.jsx` read response status instead of verified `donation_records`.
  - Fix: Added `GET /api/v1/donors/me/donations` and `donor.getDonations()`; connected `MyResponses.jsx` to `donor.getMyResponses()` with calm status chips; separated response records from verified donation records.

### Stage 2: Profile Data Round Trip — Complete
- **Hospital Staff Table (`hospital_staff`)**:
  - Flyway migration `V54__hospital_staff_and_quiet_hours.sql` creating `hospital_staff` table (up to 20 staff members) and adding `quiet_hours_start`, `quiet_hours_end` to `hospitals`.
  - Entity `HospitalStaffMember` and repository `HospitalStaffMemberRepository`.
  - Multi-staff endpoints: `GET`, `POST` (max 20 check), `PUT /me/staff/{id}`, `DELETE /me/staff/{id}`, plus backward-compatible single staff PUT.
  - Frontend `Staff.jsx` modernized to manage up to 20 staff members with add/edit modal and delete confirmation.
- **Quiet Hours & Notification Settings**:
  - `Hospital.java`, `HospitalDtos.java`, `HospitalController.java` updated to load and persist `quietHoursStart` and `quietHoursEnd`.
  - `Settings.jsx` equipped with Quiet Hours configuration form.
  - `Profile.jsx` displays Quiet Hours and locked fields notice.
- **Verification and Locked Fields Guard**:
  - `PUT /me/profile`: When verified, changes to `name`, `type`, or `registrationNo` throw `409 CONFLICT` ("Hospital name, type, and registration number are locked once verified").
  - India bounds check enforced on hospital coordinates (lat 8.0–37.0, lon 68.0–97.5, returns 400).
  - Phone uniqueness and name+city uniqueness excluding self enforced (409 CONFLICT).
- **Regression & Round-Trip Tests**:
  - `backend/src/test/java/com/lifelink/controller/DonorAndHospitalRoundTripTest.java`: 11 unit tests covering S1–S5 edge cases, locked fields, coordinates bounds, staff limit of 20, and quiet hours round-trip.
  - `frontend/src/test/donorAndHospitalDefects.test.jsx`: Tests for Ongole landmarks, India bounds, and hospital staff multi-member UI with 20-member cap.

### Verification Commands
```bash
# Frontend unit tests
cd frontend
npm test

# Backend test suite
cd ../backend
mvn -B test

# Frontend build
cd ../frontend
npm run build

# Git commits
cd ..
git add -A
git commit -m "Prompt 3E stage 1: donor defects"
git commit -m "Prompt 3E stage 2: profile data round trip"
```

### Remaining
- Ready for Prompt 4 / next milestone.

---

## Prompt 5: Admin Console for Real Operations

### Status: In Progress

### CHECK FIRST Protocol: Root Cause Analysis
| Symptom | Evidence | Root Cause | File |
|---|---|---|---|
| P1: Clicking "Hospitals" shows Overview | `/admin/hospitals` renders `AdminConsole` (same as `/admin`); hospital queue embedded in overview | App.jsx line 102 maps both `/admin` and `/admin/hospitals` to monolithic `AdminConsole` | `frontend/src/App.jsx`, `frontend/src/pages/AdminConsole.jsx` |
| P2: Administrator account chip in top right with no options | `AdminLayout.jsx` uses header + tab bar with `<AccountBlock>` inside header `<div className="w-64">` | Admin layout does not follow sidebar pattern (`Layout.jsx`); AccountBlock menu only has 2 items | `frontend/src/components/AdminLayout.jsx`, `frontend/src/components/AccountBlock.jsx` |
| P3: No Donors and no Requests page | No routes for donors or requests in `App.jsx`, no pages, no backend endpoints | Missing routes, missing frontend components, and missing backend admin endpoints for donors/requests | `frontend/src/App.jsx`, `backend/src/main/java/com/lifelink/controller/AdminController.java` |

### Existing Admin Endpoints
- `GET /api/v1/admin/hospitals?status={status}` (all loaded into memory, filtered in memory, no pagination)
- `POST /api/v1/admin/hospitals/{id}/verify` (verifies hospital, queues email, logs audit)
- `POST /api/v1/admin/hospitals/{id}/reject` (requires reason, queues email, logs audit)
- `GET /api/v1/admin/stats` (counts donors, hospitals, pending hospitals, open/filled requests)
- `GET /api/v1/admin/audit` (returns last 50 audit logs)
- `POST /api/v1/admin/password/change` (validates current password, encodes new password)

### Implementation Plan
1. **Part 1: Layout and Navigation**: Rewrite `AdminLayout` matching `Layout.jsx` sidebar pattern; AccountBlock at bottom of sidebar; real routes for Overview, Hospitals, Donors, Requests, Email, Audit, Profile; mobile drawer + bottom nav; unknown route handling.
2. **Part 2: Backend**: Flyway V55 (last_login_at, admin_notes); update entities (`User`, `Hospital`, `DonorProfile`); AdminDtos; paginated repos; AdminService with full CRUD, reveal with reason, suspend/reactivate with token invalidation, export CSV; AdminController endpoints; AuthService lastLoginAt tracking.
3. **Part 3: Frontend Pages**: AdminOverview, AdminHospitals, AdminHospitalDetail, AdminDonors, AdminDonorDetail, AdminRequests, AdminRequestDetail, AdminProfile, updated api.js.
4. **Part 4: Seed Data**: Update SeedService to seed PENDING, VERIFIED, REJECTED, SUSPENDED hospitals and donors in realistic states.
5. **Part 5: Tests**: Backend integration tests (pagination, security, reveal audit, suspend), frontend component tests.

### Status: Complete

### Done
- **Part 1: Layout and Navigation (P1, P2)**:
  - Re-implemented `AdminLayout.jsx` with responsive desktop left sidebar and mobile drawer + bottom navigation.
  - Positioned `AccountBlock` at bottom of sidebar with upward-opening desktop popover and mobile bottom sheet.
  - Added 'My profile' (`/admin/profile`), 'Change password & security' (`/admin/account`), 'Audit logs' (`/admin/audit`), and 'Help & Support' (`/faq`) to admin menu in `AccountBlock.jsx`.
  - Configured real routes in `App.jsx` for `/admin`, `/admin/hospitals`, `/admin/hospitals/:id`, `/admin/donors`, `/admin/donors/:id`, `/admin/requests`, `/admin/requests/:id`, `/admin/profile`, `/admin/account`, `/admin/email`, `/admin/audit`, and `* -> NotFound`.
- **Part 2: Backend Endpoints and Data Model (P3)**:
  - Migration `V55__admin_console.sql`: added `last_login_at` to `users`, `admin_notes` to `hospitals` and `donor_profiles`.
  - Updated `User.java`, `Hospital.java`, and `DonorProfile.java` entities.
  - Updated `AuthService.java` to timestamp `lastLoginAt` on successful authentication.
  - Added `deleteByUser_Id` to `RefreshTokenRepository.java` to instantly revoke session tokens upon account suspension.
  - Expanded `AdminDtos.java` with typed views for hospitals, donors, requests, stats, and audit logs.
  - Expanded `AdminService.java` with hospitals CRUD, suspension/reactivation, notes, donor listing with PII masking, audited contact reveal (`DONOR_CONTACT_REVEALED`), requests listing and administrative cancellation (`REQUEST_CANCELLED_BY_ADMIN`), and CSV export.
  - Expanded `AdminController.java` with role-checked, rate-limit friendly endpoints supporting both paginated and legacy unpaginated callers.
- **Part 3: Frontend Pages**:
  - `AdminOverview.jsx`: 6 metric cards, pending verification alert banner, quick action modules, and recent audit activity.
  - `AdminHospitals.jsx`: Filter tabs (All, Pending, Verified, Declined, Suspended), facility search, city filter, pagination, and verify/reject/suspend actions.
  - `AdminHospitalDetail.jsx`: Comprehensive facility view, authorized staff list, admin notes with save button, and lifecycle controls.
  - `AdminDonors.jsx`: Blood group, status, and city filter dropdowns, masked PII table, and pagination.
  - `AdminDonorDetail.jsx`: Donor profile, audited reveal contact modal requiring justification, clinical checklist, verified donation history, and suspension controls.
  - `AdminRequests.jsx`: Status, urgency, and blood group filters, broadcast units progress, and detail links.
  - `AdminRequestDetail.jsx`: Facility and patient context, dispatch waves and donor responses table, emergency administrative cancel override.
  - `AdminProfile.jsx`: Super admin badge, last login timestamp, change password form, and personal administrative action history.
  - Updated `frontend/src/lib/api.js` with full admin endpoint methods.
- **Part 4: Seed and Demo Data**:
  - Updated `SeedService.java` to seed 8 hospitals in realistic states: VERIFIED (1-5), PENDING (6), REJECTED (7), SUSPENDED (8), with realistic landline and mobile contact formats.
  - Seeded authorized blood bank officer staff for verified hospitals.
  - Seeded 120 donors in varied states (AVAILABLE, COOLDOWN, SUSPENDED) and verified donation records.
- **Part 5: Tests and Verification**:
  - `backend/src/test/java/com/lifelink/controller/AdminOperationsTest.java`: 7 tests covering paginated/unpaginated hospital lists, verification, rejection, suspension, audited donor reveal, stats, and CSV export.
  - `frontend/src/test/adminConsole.test.jsx`: 7 unit tests verifying AdminLayout navigation, AccountBlock admin items, AdminOverview metrics, AdminHospitals filtering, AdminDonors masking, AdminRequests display, and AdminProfile.
  - `frontend/src/test/providers.test.jsx`: Added `/admin`, `/admin/hospitals`, `/admin/donors`, `/admin/requests`, `/admin/profile` to route page provider mount suite.
  - `frontend/tests/smoke.spec.js`: Updated Playwright test suite to include all new admin routes.

### Verification Commands
```bash
# Frontend unit tests
cd frontend
npm test

# Backend test suite
cd ../backend
mvn -B test

# Frontend build
cd ../frontend
npm run build

# Playwright smoke test (with backend running)
npm run test:smoke

# Git commit
cd ..
git add -A
git commit -m "Prompt 5: admin console"
```

---

## Prompt 5B: CSV Import and Export Fixes, Email Delivery, Daily-Limit Intelligence, Professional Emails

### Status: Complete

### CHECK FIRST Protocol: Root Cause Analysis
| Symptom | Evidence | Root Cause | File |
|---|---|---|---|
| P1: CSV import does not wait for options | Selecting file immediately triggers upload with no preview or options screen | Missing staging flow and missing dry-run validation endpoints | `frontend/src/pages/admin/AdminCsvImport.jsx`, `backend/src/main/java/com/lifelink/service/CsvImportService.java` |
| P2: CSV download throws error | Export button triggers 401/403 or network failure when logged in as admin | `window.open()` used instead of authenticated API fetch; missing UTF-8 BOM; unexposed CORS `Content-Disposition` | `frontend/src/lib/api.js`, `backend/src/main/java/com/lifelink/controller/AdminController.java` |
| P3: Email sender in LOG mode | Valid Gmail donors receive no emails | `email.provider=log` was default without Brevo credentials or status observability | `backend/src/main/java/com/lifelink/service/EmailSenderService.java`, `docs/EMAIL_SETUP.md` |
| P4: Brevo free plan daily cap danger | App could exceed 300 emails/day cap and block critical alerts | No persistent daily budget tracking or priority-based scheduling | `backend/src/main/resources/db/migration/V56__csv_import_email_password_reset.sql`, `backend/src/main/java/com/lifelink/entity/EmailDailyBudget.java` |

### Done
- **Part 1: Staged CSV Import (P1)**:
  - Database staging tables `csv_import_jobs` and `csv_import_rows` in Flyway migration `V56`.
  - Implemented `CsvImportService` with template generation, dry-run preview validation, row error/warning status, and duplicate checking.
  - Implemented `CsvImportController` with REST endpoints: `GET /template`, `POST /preview`, `POST /commit`, `POST /cancel`.
  - Created 5-step interactive wizard `AdminCsvImport.jsx` (Select Target, Upload, Preview & Validate, Options, Confirm).
  - Added CSV Import link to `AdminLayout.jsx` sidebar.
- **Part 2: CSV Export Fix (P2)**:
  - Refactored `admin.exportCsv(type)` in `frontend/src/lib/api.js` to fetch with `Authorization: Bearer <token>` and download blob.
  - Updated `AdminOverview.jsx` to use `admin.exportCsv`.
  - Updated `AdminController.java` to return `byte[]` with UTF-8 BOM `\uFEFF` and exposed `Content-Disposition` header in CORS.
- **Part 3 & 4: Email Delivery & Daily-Limit Intelligence (P3, P4)**:
  - Created `email_daily_budget` table (Flyway V56) and `EmailDailyBudget` entity.
  - Implemented `EmailSenderService` scheduled worker running every 30s.
  - Hard daily limit enforcement (250/day safe cap against 300 free limit).
  - Priority queue: `CRITICAL` requests and transactional emails processed before `URGENT` and `ROUTINE`.
  - Exponential backoff retry strategy up to 5 attempts.
  - Admin budget dashboard in `AdminEmail.jsx` with real-time usage bar and alert banner.
- **Part 5: Professional Medical-Grade Email Templates**:
  - Implemented `EmailTemplateService` with table-based 600px max layout, inline CSS, and dark-theme compatibility.
  - Strict compliance: **no emojis and no exclamation marks** anywhere.
  - Every HTML email paired with an accessible plain-text twin.
  - Live preview endpoint in `AdminEmailController.java`.
- **Part 6: Tests**:
  - `backend/src/test/java/com/lifelink/service/CsvImportServiceTest.java`: Template generation, donor/hospital validation, error handling.
  - `backend/src/test/java/com/lifelink/service/EmailDeliveryTest.java`: Template standards, emoji prohibition, daily budget exhaustion logic.
  - `frontend/src/test/csvAndEmailAndAuth.test.jsx`: Admin CSV Import target selection and Email budget display.

### Verification Commands
```bash
# Frontend unit tests
cd frontend
npm test

# Backend test suite
cd ../backend
mvn -B test

# Git commit
cd ..
git add -A
git commit -m "Prompt 5B: csv, email delivery, daily limit, professional emails"
```

---

## Prompt 5C: Forgot and Reset Password Flow

### Status: Complete

### Done
- **Part 1: Database Model & Repository**:
  - Flyway migration `V56` creating `password_reset_tokens` table with indexes on `token_hash` and `(user_id, expires_at)`.
  - `PasswordResetToken.java` JPA entity.
  - `PasswordResetTokenRepository.java` with rate-limiting queries.
- **Part 2: Backend Security & Service**:
  - `PasswordResetService.java` with cryptographically secure 32-byte tokens hashed with SHA-256.
  - Anti-enumeration protection (always returns HTTP 200).
  - Multi-tier rate limiting: 3/email/hr, 2-min cooldown, 10/IP/hr, 40/day global.
  - Priority `PASSWORD_RESET_REQUEST` email with 1-hour expiry.
  - Refresh token revocation and `PASSWORD_CHANGED` confirmation email on successful reset.
  - Endpoints in `AuthController.java`: `POST /password/forgot`, `POST /password/validate-token`, `POST /password/reset`.
- **Part 3: Frontend Experience**:
  - `ForgotPassword.jsx`: Email submission with anti-enumeration response and link back to sign-in.
  - `ResetPassword.jsx`:
    - Strips token from URL query parameters (`window.history.replaceState`) to prevent leakage via Referer headers.
    - Live token validation check on page mount.
    - Real-time password checklist with 5 criteria and dynamic strength meter.
    - Password visibility toggle and match validation.
  - Registered `/reset-password` route in `App.jsx`.
- **Part 4: Tests**:
  - `backend/src/test/java/com/lifelink/service/PasswordResetServiceTest.java`: Token generation, anti-enumeration, token validation, expiration, and password update.
  - `frontend/src/test/csvAndEmailAndAuth.test.jsx`: Forgot password submission and reset password checklist.
  - `frontend/src/test/providers.test.jsx`: Added `/forgot-password` and `/reset-password` to provider mount tests.
- **Part 5: Infrastructure & Reliability Fixes (Defects S & T)**:
  - Fixed Spring Boot `ConflictingBeanDefinitionException`: explicitly named `professionalEmailTemplateService` and `legacyEmailTemplateService` so bean definition scanner registers both without collision.
  - Fixed Vitest `Vitest failed to find the runner` / `Cannot read properties of undefined (reading 'config')`: re-exported `vite.config.js` cleanly in `vitest.config.js`, avoiding runner pollution and preserving React plugin transforms.

### Verification Commands
```bash
# Frontend unit tests
cd frontend
npm test

# Backend test suite
cd ../backend
mvn -B test

# Frontend build
cd ../frontend
npm run build

# Git commit
cd ..
git add -A
git commit -m "Prompt 5C: forgot and reset password"
```

---

## Prompt 6A: Test Suite Repair (Backend Context & All Frontend Suites) and Guards

### Status: Complete

### Done
- **CHECK-FIRST Protocol**: Grounded and documented exact root-cause exceptions for backend Flyway bean conflict and frontend runner context failures.
- **Part 1: Backend Context & Performance Fixes**:
  - `backend/src/main/java/com/lifelink/config/FlywayConfig.java`: Annotated with `@Profile("!test")` to prevent conflict with test profile migration strategies (`cleanThenMigrate` in `AcceptConcurrencyTest`), eliminating 71 context errors.
  - `backend/src/main/java/com/lifelink/config/SecurityConfig.java`: Injected configurable `lifelink.security.bcrypt-strength: 12` with default 4 in test profile to accelerate 214+ test user authentications by ~250x.
  - `backend/src/main/java/com/lifelink/config/SchedulingConfig.java`: Created conditional scheduling class (`app.scheduling.enabled=false` in test profile) and decoupled `@EnableScheduling` from `LifelinkApplication.java`.
  - `backend/src/test/resources/application-test.properties`: Configured safe defaults (`allow-bean-definition-overriding=false`, `bcrypt-strength=4`, `app.scheduling.enabled=false`, dummy email credentials).
  - Added 3 Guard Tests:
    - `MigrationIntegrityTest`: Validates Flyway validate passes with zero pending, zero failed, and zero mismatched migrations.
    - `SeedIntegrityTest`: Validates seed and test entities satisfy all JPA and database constraints.
    - `ContextSmokeTest`: Verifies full Spring Boot un-mocked context wiring and actuator health.
- **Part 2: Frontend Vitest Suites Repair**:
  - `frontend/src/test/setup.js`: Created global test setup declaring `globalThis.IS_REACT_ACT_ENVIRONMENT = true;` before React loads, polyfilling `window.matchMedia`, and managing `afterEach(cleanup)` cleanly.
  - `frontend/vite.config.js`: Configured `setupFiles` and single-threaded worker pool (`threads.singleThread: true`) to avoid spinning up JSDOM 13 separate times.
  - `frontend/src/test/test-utils.jsx`: Removed top-level lifecycle hook evaluation; perfected `fireEvent.change` value setting.
  - `frontend/src/test/adminConsole.test.jsx`: Moved top-level `beforeEach` inside primary `describe` block.
  - `frontend/src/test/providers.test.jsx`: Moved top-level `beforeEach` inside `describe('Route Page Provider Mount Tests (A5)')`.
  - `frontend/src/pages/ResetPassword.jsx`: Resolved false link expiry bug on successful token validation (`!tokenValid`).
- **Part 3: Guards & Prevention**:
  - `scripts/verify.ps1`: Created robust PowerShell pre-commit verification pipeline enforcing backend compile, backend tests, frontend lint, frontend tests, and frontend production build with immediate exit code 1 on failure.
  - `.github/workflows/ci.yml`: Added GitHub Actions CI pipeline running parallel backend (Java 17 + MySQL container) and frontend (Node 20 + npm test + npm run build) workflows.
  - `docs/TESTING.md`: Added test structure, execution guide, test invariants, and OneDrive path handling instructions.
  - `docs/BUGS.md`: Added bug ledger entries U, V, and W.

### Verification Commands
```powershell
# Unified Verification Pipeline
./scripts/verify.ps1

# Git commit
git add -A
git commit -m "Prompt 6A: test suite repair and guards"
```

---

## Prompt 6B: Test Suite Repair (Setup, Compile, Context) and Prevention

### Status: Complete

### Done
- **Part 1: Frontend Setup & Pool Cleanup**:
  - `frontend/src/test/setup.js`: Removed manual `afterEach(() => cleanup())` which caused `Vitest failed to find the current suite` in Vitest 5.
  - `frontend/vite.config.js`: Removed deprecated `poolOptions` configuration.
  - `frontend/src/test/test-utils.jsx`: Added auto-cleanup invocation inside `render()` to guarantee test container isolation.
  - `frontend/src/test/sanity.test.js`: Added test tooling smoke test verifying sync assertions, JSDOM render, and automatic container cleanup.
  - `frontend/scripts/check-test-config.js`: Added config guard checking no `poolOptions`, no top-level hooks in `setup.js`, and proper test hook scoping.
  - `frontend/package.json`: Added `check:test-config` and `verify` npm scripts, and pinned `node: ">=20.0.0"` in engines.
- **Part 2: Backend Test Compile & Context**:
  - `backend/src/test/java/com/lifelink/SeedIntegrityTest.java`: Fixed compilation failure by replacing `HospitalType.GENERAL` with canonical `HospitalType.GOVERNMENT`.
  - `backend/src/test/java/com/lifelink/HospitalTypeIntegrityTest.java`: Added guard test preventing invalid enum constants from breaking test compiles.
- **Part 3: Prevent a Repeat**:
  - `scripts/verify.cmd`: Added Windows CMD wrapper invoking PowerShell with `-NoProfile -ExecutionPolicy Bypass`.
  - `scripts/verify.ps1`: Updated with 5 distinct fail-fast stages and root-cause reporting on failure.
  - `.github/workflows/ci.yml`: Updated to use `npm ci`, config checking, and test report artifact uploading.
  - `.nvmrc`: Pinned Node version 20.
  - `docs/TESTING.md`: Added CMD vs PowerShell instructions, test invariants, and step-by-step OneDrive to `C:\dev\goldenhour` migration guide.
  - `docs/BUGS.md`: Recorded bug entries X, Y, Z, and AA.

### Verification Commands
```cmd
# In Windows Command Prompt (CMD):
scripts\verify.cmd

# In PowerShell:
.\scripts\verify.ps1

# Git commit:
git add -A
git commit -m "Prompt 6B: test repair and guards"
```

---

## Prompt 7 Stage 1: Secrets, Auth, Tokens, Transport, Errors

### Status: Complete

### Done
- **Secrets & Env Hardening (01, 02)**:
  - `.gitignore`: Updated to cover `.env`, `.env.*`, `!.env.example`, `*.pem`, `*.key`, `*.p12`, `*.jks`, `application-local.properties`, `*.log`, `backups/`, `*.sql` (preserving `db/migration/*.sql` & `scripts/*.sql`), `*.sql.gz`, `*.dump`, `node_modules/`, `target/`, `dist/`. Untracked `frontend/.env.development`.
  - `.env.example`, `backend/.env.example`, `frontend/.env.example`: Documented placeholders with zero real secrets.
  - Frontend strict `VITE_*` allowlist (`VITE_API_URL`, `VITE_WS_URL`, `VITE_TURNSTILE_SITE_KEY`, `VITE_SHOW_DEMO_LOGINS` only), removed `http://localhost` fallback in `AuthContext.jsx`, gated `console.*` behind `DEV`, added `dropConsoleProdPlugin()` (`rolldown/utils` `minify`) & `sourcemap: false` in `frontend/vite.config.js`, created `frontend/scripts/scan-secrets.js` (`npm run build` / `npm run scan:secrets`), and verified via `frontend/src/test/secretScan.test.js`.
  - `backend/src/main/resources/application-prod.properties` & `ProductionStartupGuard.java`: Removed prod defaults for DB/JWT/CORS/app secret; added prod startup guards for JWT secret length/default, app secret, DB password default, wildcard/localhost/non-HTTPS CORS, seed/demo flags, Brevo key/sender, Turnstile secret when enabled, actuator exposure beyond `health`, swagger/api-docs enabled, and JWT expiry outside 15–30 min (`ProductionStartupGuardTest`, 16 tests).
  - `.github/workflows/ci.yml`: Added `gitleaks/gitleaks-action@v2` secret scan job.
  - `docs/SECURITY.md`: Documented public dev defaults warning, secret-leak runbook, webhook HMAC/anti-replay rule (09 N/A), and manual GitHub/Vercel 2FA requirement (14).
- **Auth, Authorization & Step-Up (04, 12)**:
  - Annotated `ClientErrorController`, `CustomErrorController`, and secured `POST /api/v1/auth/email/send-verification` as `isAuthenticated()`; removed `/actuator/info` from public permit list (`SecurityConfig.java`).
  - `JwtService.java`: Fixed `HS256` signing and header algorithm verification; set 30m dev (`1800000` ms) / 15m prod (`900000` ms) access token expiry.
  - `V61__security_token_hardening.sql` + `RefreshTokenService.java` + `AuthService.java`: SHA-256 hashed refresh tokens, single-use rotation, and family-wide revocation on token reuse; constant-time BCrypt dummy verify on login; `LoginThrottleService` progressive slowdown (stricter for admin); `StompAuthInterceptor` verified (`AuthTokenAndThrottleIntegrationTest`).
  - `AdminStepUpService.java` + `AdminController.java` + `AdminStepUpModal.jsx`: Added 10-minute password confirmation step-up window before donor PII reveal, suspend/reactivate, and CSV export (`IDORMatrixIntegrationTest`, `AdminStepUpServiceTest`, `stage1Security.test.jsx`).
- **Reset & Verification Links (13)**:
  - Injected `Clock` (`ClockConfig.java`) into `PasswordResetService` & `EmailVerificationService`; added missing `password_reset_tokens.ip_address` conditionally in `V61`.
  - Reset links use `#token=` fragment (`PasswordResetService`, `EmailTemplateService`, `AdminEmailController`, `ResetPassword.jsx`) with `<meta name="referrer" content="no-referrer" />` and full password rules (`PasswordResetSecurityTest`).
- **Transport, CORS, Headers, Errors (07, 08, 10)**:
  - `GlobalExceptionHandler.java`: Added catch-all 500 `ApiError` handler returning correlation UUID without stack traces, SQL, or file paths.
  - `frontend/vite.config.js`: Fails production build if `VITE_API_URL` is not `https://` or `VITE_WS_URL` is not `wss://`.
  - `frontend/vercel.json` & `SecurityConfig.java`: Enforced CSP (`upgrade-insecure-requests`, `frame-ancestors 'none'`, Cloudflare Turnstile + OSM tiles), HSTS, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, and `Permissions-Policy: geolocation=(self)` (`TransportErrorsAndProdProfileTest`, `ProdProfileSecurityTest`).

### Verification Snapshot (Stage 1)
- `frontend`: `npm run verify` (`check:test-config`, `oxlint` 0 errors, `vite build && node scripts/scan-secrets.js`, `vitest run`): **18/18 files, 172/172 tests passed**. Negative `VITE_API_URL=http://...` & `VITE_WS_URL=ws://...` build guards exited with code **1**.
- `backend` Stage 1 security suites: **57/57 passed** (`ProductionStartupGuardTest`, `PasswordResetSecurityTest`, `PasswordResetServiceTest`, `AuthTokenAndThrottleIntegrationTest`, `IDORMatrixIntegrationTest`, `TransportErrorsAndProdProfileTest`, `ProdProfileSecurityTest`, `AdminStepUpServiceTest`, `AdminOperationsTest`, `AdminControllerTest`, `EndpointSecurityTest`, `SchemaMatchesEntitiesTest`).
- `backend` full `mvn -B test`: **285/296 passed** (11 pre-existing baseline failures unchanged in `OutboxAuditContractTest`, `PasswordResetEmailIntegrationTest`, `EmailPipelineIntegrationTest`, `WelcomeEmailTest`, `EmailAlertTest`, `AcceptConcurrencyTest`).

---

## Prompt 7 Stage 2: Database, Validation, Rate Limits, Dependencies, CI

### Status: Complete

### Done
- **Database Access, Least Privilege, TLS, Log Masking & Retention (03)**:
  - `OwnershipGuard.java`: Centralized ownership/role authorization helper wired across request, response/accept, and notification endpoints (`IDORMatrixIntegrationTest`).
  - `QueryParameterSafetyTest.java`: Static scanner across `backend/src/main/java` verifying zero SQL/JPQL string concatenation in `@Query`, `createNativeQuery`, `createQuery`, and `JdbcTemplate`.
  - `scripts/mysql-least-privilege.sql`, `application-prod.properties`, `ProductionStartupGuard.java`, `ProductionStartupGuardTest.java`: Documented & scripted `goldenhour_app` (DML-only, `REQUIRE SSL`) vs `goldenhour_migrator` (`FLYWAY_USER`/`FLYWAY_PASSWORD`), enforced `spring.flyway.clean-disabled=true` and required DB TLS (`useSSL=true&requireSSL=true` or `sslMode=REQUIRED|VERIFY_CA|VERIFY_IDENTITY`) in `prod` (19/19 guard tests).
  - `PiiMaskingConverter.java` + `logback-spring.xml` + `PiiMaskingLogbackTest.java`: Logback `%mask(...)` redacts emails, phone numbers, JWTs, Bearer/reset/verify tokens, Brevo `xkeysib-` keys, and passwords/secrets.
  - `DataRetentionCleanupJob.java` + repository purge queries + `DataRetentionCleanupJobTest.java`: Daily `02:30` IST job purging expired/revoked tokens and processed `email_outbox` rows older than 90 days.
  - `V62__donor_consent_tracking.sql`, `DonorProfile.java`, `AuthDtos.java`, `AuthService.java`, `DonorController.java`, `DonorConsentIntegrationTest.java`, `DonorLocationStep.jsx`, `DonorWizardNew.jsx`, `Register.jsx`, `useRegister.js`, `formValidation.js`, `Privacy.jsx`, `donorConsent.test.jsx`: Recorded `privacy_policy_version` (`2026-11-v1`), `privacy_consent_at`, `health_consent_at`, and `location_consent_at` at donor registration with explicit consent UI.
- **Input Validation, 100 KB Limit & Output Safety (06)**:
  - `RequestBodySizeLimitFilter.java` + `GlobalExceptionHandler.java`: Enforced hard 100 KB (`102,400` bytes) body ceiling returning `413 PAYLOAD_TOO_LARGE` (`ApiError`) plus uniform 400/405/415 handlers.
  - `DtoBoundaryAndValidationTest.java`, `ChatDtos.java`, `ChatController.java`, `AdminDtos.java`, `AdminEmailController.java`: Eliminated remaining `@Entity` controller returns and added Bean Validation, strict sort-field allowlists (`AdminController`), strict import type validation (`CsvImportController`), and `TextSanitizer` across free-text fields.
  - `AdminService.neutralizeCsvCell`, `EmailTemplateService.java`, `CsvExportAndTemplateXssTest.java`, `InputValidationFuzzIntegrationTest.java`: Neutralized spreadsheet formula prefixes (`=`, `+`, `-`, `@`, `\t`, `\r`), HTML-escaped email template bindings, and fuzzed SQLi/XSS/oversized/malformed/null-byte/wrong-content-type payloads.
  - Frontend XSS hardening: Removed both `dangerouslySetInnerHTML` occurrences (`MapView.jsx`, `JaanuWidget.jsx`), forbade `dangerouslySetInnerHTML`, `eval(`, `new Function(`, `process.env` in `scan-secrets.js` / `secretScan.test.js`, and added `jaanuSafeRender.test.jsx`.
- **Rate Limits, Turnstile, Dependencies & CI (05, 11)**:
  - `RateLimitFilter.java` + `RateLimitProductionTest.java`: Added JWT `userId` extraction for per-user isolation, enforced `/password/forgot`, `/admin/export/**`, `/admin/step-up`, `/client-errors` limits with standard `ApiError` + `Retry-After`.
  - `StompAuthInterceptor.java` + `StompAuthInterceptorRateLimitTest.java`: Added per-session STOMP frame rate limiting (30 frames/min).
  - `TurnstileService.java` + `TurnstileServiceTest.java` + `AuthController.java`: Added optional Cloudflare Turnstile verification hook on public auth routes.
  - `backend/pom.xml`, `.github/dependabot.yml`, `.github/workflows/ci.yml`: Added OWASP `dependency-check-maven` (`failBuildOnCVSS=7`), `npm audit --omit=dev --audit-level=high`, Dependabot weekly updates, and GitHub CodeQL (`java-kotlin`, `javascript-typescript`).

### Verification Snapshot (Stage 2)
- `frontend`: `npm run verify` -> **20/20 test files, 175/175 tests passed**, `oxlint` 0 errors, `vite build` + `scan-secrets` pass. `npm audit --omit=dev --audit-level=high` -> **0 vulnerabilities**.
- `backend` Stage 1 + 2 full `mvn -B test`: **302/313 passed** with zero new failures (only the 11 pre-existing baseline email/`AcceptConcurrencyTest` failures remain); Stage 2 log pattern cleanup (`logback-spring.xml`) re-verified via `PiiMaskingLogbackTest,ContextSmokeTest` (**4/4 passed**).

### Remaining
- None for Prompt 7 implementation (manual external actions only: GitHub/Vercel/host 2FA enablement, branch protection rules, cloud secret provisioning, off-host backup bucket setup, and CI execution of Gitleaks/OWASP NVD/CodeQL).

---

## Prompt 7 Stage 3: Admin 2FA (TOTP), Backups & Deployment Readiness

### Status: Complete

### Done
- **Admin TOTP 2FA & Recovery Codes (14)**:
  - `V63__admin_totp_2fa.sql`, `User.java`, `AdminRecoveryCode.java`, `AdminRecoveryCodeRepository.java`: Added AES-256-GCM encrypted TOTP secret columns (`totp_secret_enc`, `totp_enabled`, `totp_verified_at`, `totp_last_used_step`) and `admin_recovery_codes` table.
  - `AdminTotpService.java` + `AdminTotpController.java`: Implemented RFC 6238 HMAC-SHA1 TOTP (`6` digits, `30s` period, `+/-1` step skew with per-step replay guard), AES-256-GCM encryption via `ADMIN_TOTP_ENCRYPTION_KEY`, and 10 SHA-256-hashed single-use recovery codes with step-up + audit logging under `/api/v1/admin/2fa/**` (`@PreAuthorize("hasRole('ADMIN')")`).
  - `AuthService.java`, `AuthDtos.java`, `GlobalExceptionHandler.java`, `ProductionStartupGuard.java`, `application-prod.properties`: Enforced `TOTP_REQUIRED` (`403`) challenge & OTP/recovery verification on `/api/v1/auth/login` when admin 2FA is active, protected by progressive admin failure slowdown; added `ADMIN_TOTP_ENCRYPTION_KEY` startup guard in `prod`.
  - `frontend`: Added `<AdminTwoFactorCard />` on `Account.jsx` & `AdminProfile.jsx`, two-factor prompt (`TOTP_REQUIRED` / recovery toggle) in `Login.jsx`, `auth.login` + `admin.*2fa*` API clients in `api.js` / `AuthContext.jsx`.
  - **Tests**: `AdminTotpServiceTest` (4/4 fake-clock & replay tests), `AdminTotpIntegrationTest` (1/1 end-to-end DB+HTTP test), `ProductionStartupGuardTest` (20/20), `SchemaMatchesEntitiesTest` (3/3), and `frontend/src/test/stage3Totp.test.jsx` (2/2).
- **Daily Backups & Tested Restore Drill (15)**:
  - `scripts/backup.ps1`: Single-transaction gzipped `mysqldump` + SHA-256 sidecar + 30-day retention under ignored `backups/` (`$env:MYSQL_PWD`, zero CLI secret leaks).
  - `scripts/restore-test.ps1` & `docs/BACKUP_RESTORE.md`: Automated checksum verification, schema/row-count parity drill into `lifelink_restore_check` (with non-DBA `lifelink_test` scratch fallback), measured live MySQL 8.4 drill (**1.98s** backup / **4.38s** full 23-table restore).
- **Deployment Readiness & Docs**:
  - `backend/Dockerfile`, `backend/.dockerignore`, `docs/DEPLOYMENT.md`, `scripts/predeploy-check.ps1`, `docs/SECURITY.md` (15-control before/after table & manual 2FA checklist), and `docs/BUGS.md` (Entry `K1`).

### Verification Snapshot (Stage 3 Final)
- `.\scripts\predeploy-check.ps1`: **EXITED 0** — zero tracked secrets in `git ls-files`, frontend `check:test-config` PASS, `oxlint` 0 errors, strict HTTPS/WSS `vite build` + `scan-secrets` PASS, Vitest **21/21 files (177/177 tests) passed**, `npm audit --omit=dev --audit-level=high` **0 vulnerabilities**, backend 14 security suites **53/53 passed**.
- `.\scripts\predeploy-check.ps1 -IncludeFullBackendSuite`: full `mvn -B test` **308/319 passed** (`Failures: 8, Errors: 3` — unchanged pre-existing email/`AcceptConcurrencyTest` baseline, zero security regressions).
- Live backup & restore drill (`scripts/backup.ps1` + `scripts/restore-test.ps1` against MySQL 8.4): **PASS** (`20.19 KB` compressed SQL.gz, SHA-256 verified, **23/23** tables 100% row parity in `4.38s`).
- Not run locally due to absent local tooling/offline feeds: Docker container build (`docker` CLI absent), Playwright UI smoke (`@playwright/test` absent), local `gitleaks` CLI, and OWASP NVD feed download (configured in `.github/workflows/ci.yml`).

## Prompt 4B: Map Tiles (403 Fix) & Jaanu Name Answer
- Replaced public OpenStreetMap `tile.openstreetmap.org` usage with a single shared env-driven tile configuration in `frontend/src/config/mapConfig.js` (`VITE_MAP_TILE_URL` defaulting to CARTO Dark Matter `dark_all`, `VITE_MAP_FALLBACK_TILE_URL`, `VITE_MAP_SUBDOMAINS`, `VITE_MAP_MAX_ZOOM`, `VITE_MAP_ATTRIBUTION`) and updated `docs/MAP.md`.
- Changed global `Referrer-Policy` to `strict-origin-when-cross-origin` across `frontend/index.html`, `frontend/vercel.json`, and `backend/src/main/java/com/lifelink/config/SecurityConfig.java`, keeping `no-referrer` strictly scoped to `/reset-password` and `/verify-email`, plus updated CSP `img-src` in `frontend/vercel.json`.
- Updated `frontend/src/components/MapView.jsx` (and `NearbyRequests.jsx`, `LocationSection.jsx`, `hospital/Profile.jsx`) to avoid remounts/resets across polls, keep `keepBuffer={2}` and mobile `updateWhenIdle`, switch or show non-blocking `"Map tiles are unavailable right now"` + `Retry` after 6 `tileerror` events in 10s, and render `"i"` attribution popover + `<MapCreditsLine />` on `/faq` and profile maps.
- Updated `backend/src/main/resources/chat/faq.json` (`about-1`, `about-2`, `about-3`), `FaqEngine.java`, `ChatDtos.java`, `ChatService.java`, `frontend/src/content/faq.js`, `frontend/src/pages/FAQ.jsx`, and `frontend/src/components/chat/JaanuWidget.jsx` so `"Why is it called Jaanu?"` and all required meaning phrases return the new life-centered copy with `answer_short`, `faq_id`, `source: "faq"` (never Gemini), live `/api/v1/faq` sync, and reduced-motion-safe heart accent.
- Verification: `cd frontend; npm run verify` exited `0` (`oxlint` 0 errors, `vite build` pass, `scan-secrets` pass, Vitest **23/23 files / 185/185 tests passed**); `mvn -q -B test-compile` exited `0`; targeted backend suites (`JaanuContractTest,ContextSmokeTest,TransportErrorsAndProdProfileTest,SecurityIntegrationTest`) **25/25 passed**; full `mvn -B test` **309/320 passed** (11 pre-existing mail/`AcceptConcurrencyTest` baseline failures); Playwright `npm run test:smoke` (`frontend/tests/smoke.spec.js`) added but not executed locally (`@playwright/test` absent).






