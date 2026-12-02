# Testing Report - GoldenHour Blood Donor System

## Progress

### Completed Stages
- **Stage 0**: Baseline and contract ✓
- **Stage 2 (in progress)**: Backend HTTP integration tests
  - Auth journey ✓
  - Hospital approval ✓
  - Security & IDOR ✓

### Test Count (by test methods, not parameterized rows)
- **HTTP Integration Tests**: 36 methods
  - AuthIntegrationTest: 9 methods ✓
  - HospitalApprovalIntegrationTest: 8 methods ✓
  - SecurityIntegrationTest: 11 methods ✓
  - IDORSecurityTest: 5 methods ✓
  - RateLimitProductionTest: 4 methods ✓
  
- **Unit Tests**: 14 methods
  - CompatibilityServiceTest: 3 methods (70 parameterized blood group pairs) ✓
  - GeoServiceTest: 4 methods ✓
  - AcceptConcurrencyTest: 5 methods ✓
  - TextSanitizerTest: 5 methods ✓ (existing)
  - RateLimitFilterTest: 3 methods ✓ (existing)
  - EndpointSecurityTest: 1 method ✓

- **Total**: 50 test methods (131 total including parameterized), all passing ✓

### Bugs Found and Fixed

1. **TEST BUG: Rate limiting interfered with integration tests**
   - **File Changed**: `backend/src/main/java/com/lifelink/security/RateLimitFilter.java`, `backend/src/test/resources/application-test.properties`
   - **Classification**: TEST BUG - production code needed test configuration support
   - **Reason**: RateLimitFilter lacked a configurable enabled flag; added property to disable in tests
   - **Symptom**: 429 Too Many Requests during test runs
   - **Root Cause**: RateLimitFilter was always enabled, even in test profile
   - **Fix**: Added `lifelink.rate-limit.enabled` property with default true, set to false in application-test.properties
   - **Covering Test**: All integration tests now pass without unwanted rate limiting

2. **TEST BUG: TestData validation failures**
   - **File Changed**: `backend/src/test/java/com/lifelink/integration/TestData.java`
   - **Classification**: TEST BUG - no production file changed
   - **Reason**: Test data generator produced invalid test input (UUID in fullName field)
   - **Symptom**: 400 validation errors for fullName field containing UUID characters
   - **Root Cause**: UUID.randomUUID() generates strings with dashes and numbers, but fullName validation only allows letters, spaces, apostrophes, dots, and hyphens
   - **Fix**: Changed TestData to use simple static strings like "Test Donor Alpha"
   - **Covering Test**: AuthIntegrationTest.registerDonorSuccess

3. **TEST BUG: TestData Map.of() argument limit exceeded**
   - **File Changed**: `backend/src/test/java/com/lifelink/integration/TestData.java`
   - **Classification**: TEST BUG - no production file changed
   - **Reason**: Java Map.of() has 10-pair limit; test helper exceeded it
   - **Symptom**: Compilation error - Map.of() called with more than 10 key-value pairs
   - **Root Cause**: Java's Map.of() convenience method only supports up to 10 pairs
   - **Fix**: Switched to HashMap with explicit put() calls
   - **Covering Test**: All integration tests using TestData

4. **TEST BUG: Hospital registration collisions in tests**
   - **File Changed**: `backend/src/test/java/com/lifelink/integration/TestData.java`
   - **Classification**: TEST BUG - no production file changed
   - **Reason**: Test data generator produced non-unique hospital names and registration numbers
   - **Symptom**: 409 DUPLICATE_ACCOUNT when creating test hospitals
   - **Root Cause**: Hospital name and registrationNo need uniqueness across all tests
   - **Fix**: TestData now generates unique names with timestamp+random for every hospital
   - **Covering Test**: All tests creating hospitals

5. **TEST BUG: IDOR tests selected wrong hospital for verification**
   - **File Changed**: `backend/src/test/java/com/lifelink/integration/IDORSecurityTest.java`
   - **Classification**: TEST BUG - no production file changed
   - **Reason**: Test assumed hospitals[0] was hospitalA, but list order was not guaranteed
   - **Symptom**: POST /requests returned 403 instead of 201, IDOR check never executed
   - **Root Cause**: When listing PENDING hospitals, test verified hospitals[0] but didn't ensure it was hospitalA
   - **Fix**: Filter hospitals by email to find the correct one: `Arrays.stream(hospitals).filter(h -> email.equals(h.get("email"))).findFirst()`
   - **Covering Test**: IDORSecurityTest.hospitalBCannotReadHospitalARequest, hospitalBCannotCancelHospitalARequest

6. **TEST BUG: AuthHelper component scanning caused non-web test failures**
   - **File Changed**: `backend/src/test/java/com/lifelink/integration/AuthHelper.java`, `TestData.java`, `DbCleaner.java`, `IntegrationTestConfig.java` (new), `AbstractIntegrationTest.java`, `RateLimitProductionTest.java`
   - **Classification**: TEST BUG - no production file changed
   - **Reason**: @Component on test helpers caused Spring to load them in non-web tests without MockMvc
   - **Symptom**: EndpointSecurityTest and AcceptConcurrencyTest failed with "No qualifying bean of type MockMvc"
   - **Root Cause**: AuthHelper, TestData, DbCleaner were marked @Component, Spring loaded them everywhere
   - **Fix**: Removed @Component, created IntegrationTestConfig @TestConfiguration to wire them only in integration tests
   - **Covering Test**: All tests now start without context failures

## Remaining Work

### Stage 2: Backend HTTP Integration (IN PROGRESS)
- [x] Auth journey (9 tests)
- [x] Hospital approval journey (8 tests)  
- [x] Security batch: no token 401, role matrix 403, IDOR tests, error body shapes, no password hashes/tokens in responses (11 tests + 5 IDOR tests)
- [x] Rate limit production test (4 tests): realistic polling never 429, burst logins hit 429 with Retry-After, limiter enabled by default
- [ ] Matching (waves, expiry, catch-up) and accept flow (idempotent, fills, AUTO_CLOSED, 409, decline, cancel)
- [ ] Contact and privacy, notifications, eligibility surface

### Stage 3: Real-time, Concurrency, Data
- [ ] WebSocket (JWT auth, NEW_ALERT, DONOR_ACCEPTED, REQUEST_FILLED, security)
- [ ] Concurrency (100 donors, same donor 20x, two requests)
- [ ] WaveScheduler.tick() direct call
- [ ] Seed test (8 hospitals, 120 donors, 2 requests, no duplicates, alerts sent)
- [ ] Flyway (clean-and-migrate twice)

### Stage 1: Backend Unit Tests
- [x] CompatibilityService blood group pairs (70 parameterized tests)
- [ ] CompatibilityService exclusionReasons (age, weight, cooldown, location, consent, health, multiple)
- [x] GeoService (distance symmetry, latitude 111.2 km, boundingBox, India limits)
- [ ] RegistrationRules (phone, Gmail, password, age, duplicates, hospital)
- [ ] JwtService (round trip, expired, tampered, wrong secret)
- [ ] MatchingService (ranking, no duplicates, skip ineligible, radius, catchUpForDonor, events)
- [ ] WaveService (radius progression, interval, closed/expired skip)
- [ ] AcceptService (idempotent, non-NOTIFIED error, claimSlot=0 error, no response 403, events)
- [ ] AdminService, ContactService, donor view nextEligibleDate
- [ ] TextSanitizer, production startup guard, Turnstile filter

### Stage 4: Frontend Tests (Vitest, RTL, MSW v2)
- [ ] Pure logic (validation, IST parser, labels, reach-window deadline, eligibility, FAQ search)
- [ ] Theme contrast test (WCAG 4.5:1, 3:1 for borders/icons, both themes)
- [ ] API layer (token attachment, 401 refresh retry, 403 handling, HOSPITAL_NOT_VERIFIED)
- [ ] Components (ProtectedRoute, Login, Register wizard, LocationPicker, dashboards, accept/decline, tracker, admin, RealtimeProvider)
- [ ] Regression tests (hospital→donor endpoint, /admin/hospitals exists, section independence)
- [ ] npm run build and npm audit

### Stage 5: Smoke Script, Coverage, Report
- [ ] scripts/smoke-test.ps1 (full workflow, PowerShell 5.1, exit codes)
- [ ] JaCoCo and Vitest coverage (aim 70% service packages)
- [ ] docs/TESTING.md completion
- [ ] Final report table

## Configuration Verification

✓ **Rate limiting is ENABLED by default** in production:
- `backend/src/main/java/com/lifelink/security/RateLimitFilter.java`: `@Value("${lifelink.rate-limit.enabled:true}")`
- `application.properties`: No override (defaults to true)
- `application-prod.properties`: No override (defaults to true)
- `application-test.properties`: Set to false for integration tests
- **Covering Test**: RateLimitProductionTest confirms enabled=true and realistic polling never hits 429

## NOT IMPLEMENTED (tests skipped)
- Audit log endpoints
- JWT token rotation
- Cloudflare Turnstile

## Manual Testing Required
- Browser geolocation API
- Real map tiles rendering
- Real address search service (geocoder stubbed in tests)
- Cloudflare Turnstile challenges
- Real phone number verification
- Full WCAG compliance with assistive technologies

---

## Batch 0 Bug Fixes (feature/realism)

### Fixes applied

| # | Item | Root cause | Files changed | Verified |
|---|---|---|---|---|
| 0.1 | Eligibility date IST | `new Date().toISOString()` uses UTC midnight | `EligibilityChecker.jsx`, `eligibilityChecker.js` | Manual |
| 0.2 | HospitalType.OTHER | Missing enum value + missing ENUM DB value | `HospitalType.java`, `Hospital.java`, `V50__add_hospital_type_other_and_gender_prefer_not_to_say.sql`, `HospitalDetailsStep.jsx` | Manual |
| 0.3 | Gender segmented control | Native `<select>` not themed/accessible | `GenderSegment.jsx` (new), `DonorProfileStep.jsx`, `EligibilityChecker.jsx` | Manual |
| 0.4 | Hospital registration 400 | Frontend sent `pincode`, backend expects `postalCode` | `useRegister.js` | Manual |
| 0.5 | CreateRequest form | No blood group/units fields; wrong DTO field names | `CreateRequest.jsx` (full rewrite) | Manual |
| 0.6 | Profile menu | No account menu in any layout | `Layout.jsx` (full rewrite with `AccountMenu`) | Manual |
| 0.7 | Map zoom | No `minZoom`, no `worldCopyJump`, map not shown when no markers | `NearbyRequests.jsx` | Manual |
| 0.8 | Email not delivered | No `EmailSender` implementation, no outbox processor | `EmailSender.java`, `LogEmailSender.java`, `BrevoEmailSender.java`, `EmailOutboxProcessor.java`, `EmailTemplates.java`, `EmailType.java` (+DONOR_WELCOME), `AuthService.java` (welcome email on register) | Manual |

### Tests NOT written in Batch 0 → NOW WRITTEN
- [x] 0.2 + 0.8: `EmailAlertTest.java` — O- request queues alert only for O- donors; hospital with type=OTHER registers OK
- [x] 0.8: `WelcomeEmailTest.java` — donor registration queues DONOR_WELCOME; duplicate registration does not
- [ ] 0.1: Eligibility future-date validation unit test (Vitest frontend)
- [ ] 0.5: CreateRequest end-to-end test (happy path 201, field validation 400)

### PRODUCT BUGs documented
- Deadline calculated from localStorage (not server `reachDeadline`) — fix in Prompt 1
- **PRODUCT BUG: `emailVerified` is always `false` for new users** — email verification flow not yet built.
  - Impact: `RequestAlertEmailService.isEligibleForEmail()` checks `donor.isEmailVerified()` and returns false,
    so newly-registered donors never receive blood request alert emails in production.
  - `EmailAlertTest` works around this by calling `users.save(u.setEmailVerified(true))` after registration.
  - Fix needed: POST `/auth/verify-email?token=<token>` endpoint; token in DONOR_WELCOME email.

### Dead code cleaned up
- `LocationPicker.jsx`: removed unused `MapPin` import and dead `handlePresetSelect` function (presets tab was removed in 0.7)
- `TestData.java`: `pincode` → `postalCode` to match `RegisterHospitalRequest` DTO (was causing silent 400s in tests)
- `DbCleaner.java`: added `email_outbox` to truncation list

---

## Batch 1 — Donation Lifecycle (2026-11-02)

### Items covered

#### 1. `reachDeadline` — server-computed, replaces localStorage
**Status: DONE**

- `ContactDtos.HospitalContactView` — added `reachDeadline` field (LocalDateTime).
- `ContactService.computeReachDeadline()` — static helper; CRITICAL=60 min, URGENT=180 min, ROUTINE=null, capped at `expiresAt`.
- `NearbyRequests.jsx` — removed `REACH_WINDOWS`, `localStorage.setItem(accept_${requestId})`, and dead `calculateDeadline()`. `deadlineInfo` now reads `contact.reachDeadline` directly.

**Tests written:**
- `ContactServiceTest.java` (7 unit tests): CRITICAL window fits, CRITICAL capped at expiry, CRITICAL exact boundary, URGENT window fits, URGENT capped, ROUTINE=null, null acceptedAt=null.

**Risk:** `DonorResponseRepository.markAccepted()` confirmed to set `responded_at = :now` (line 42) — deadline computation is safe.

#### 2. Re-matching after withdraw/no-show
**Status: DONE**

- `AcceptService.withdraw()` — replaced `// TODO` with `matching.notifyWave(fresh, fresh.getCurrentRadiusKm())` guarded by `OPEN` status check.
- `AcceptService.noShow()` — replaced `// TODO` with: queue `COOLDOWN_REMINDER` outbox entry for donor + same `notifyWave` call.
- `MatchingService` injected via `@RequiredArgsConstructor` — no circular dependency confirmed.

**Performance note:** re-matching runs inside `@Transactional` on withdraw/no-show. If matching is slow the HTTP response will block. Acceptable for now; extract to async if P99 > 500 ms in load tests.

**Test not yet written:** AcceptService withdraw → notifyWave integration test (added to backlog below).

#### 3. Email verification flow
**Status: DONE (backend + VerifyEmail page + AccountSection)**

Backend (already existed, completed in this batch):
- `EmailVerificationService.generateVerificationToken()` added — called by `EmailOutboxProcessor` when processing `DONOR_WELCOME` to embed a verify link in the welcome email.
- `EmailTemplates.welcomeBody(name, appBaseUrl, verifyUrl)` overload — includes verify button when token non-null.

Frontend:
- `VerifyEmail.jsx` — public page at `/verify-email?token=…`; loading / success / error / missing-token states.
- `App.jsx` — public route added.
- `AccountSection.jsx` — fetches `emailVerified` from `GET /donors/me/profile`; shows status chip; "Send verification email" button calls `POST /auth/email/send-verification`; handles 429 (rate-limited) and 400 (already verified).

**PRODUCT BUG (partially resolved):**
`emailVerified=false` blocked all request alerts for new users. The welcome email now embeds the verify link so users can verify in one click. The bug is fixed for new registrations going forward; existing unverified users see the button in AccountSection.

The `EmailAlertTest` workaround (`users.save(u.setEmailVerified(true))`) remains valid — it tests the alert logic in isolation, not the verification flow.

### Still open (backlog)

| # | Item | Type |
|---|------|------|
| B1-T1 | `AcceptService` withdraw/no-show re-matching integration test | TEST BUG (not written) |
| B1-T2 | `VerifyEmail.jsx` Vitest component test (loading, success, error, missing-token) | TEST BUG (not written) |
| B0-T1 | Eligibility future-date validation Vitest test | TEST BUG (not written) |
| B0-T2 | CreateRequest end-to-end test (happy path 201, field validation 400) | TEST BUG (not written) |

### Dead code cleaned up (Batch 1)
- `NearbyRequests.jsx`: removed `REACH_WINDOWS` import, localStorage write, and dead `calculateDeadline()`.
- `reachWindows.js` remains in `frontend/src/config/` — not imported by NearbyRequests, check before deleting.

---

## Batch: Email System Completion (2026-11-03)

### What was done

**PRODUCT BUG fixed:**
- `EmailOutboxRepository.findPendingEmailsOrderedByPriority` used `ORDER BY e.request.urgency DESC` which NPEs for rows with `request IS NULL` (e.g. `DONOR_WELCOME`, `EMAIL_VERIFICATION`). Fixed with a `LEFT JOIN` + `CASE WHEN` ordering.

**T-01 through T-08, T-10, T-11, T-12 — now DONE:**

| Item | File | Change |
|------|------|--------|
| T-01 ACCEPTED_CONFIRMATION body | `EmailTemplates.java` | `acceptedConfirmationBody()` with hospital name, address, phone, deadline |
| T-02 HOSPITAL_DONOR_ACCEPTED body | `EmailTemplates.java` | `hospitalDonorAcceptedBody()` — first name only (privacy) |
| T-03 REQUEST_FILLED body | `EmailTemplates.java` | `requestFilledBody()` |
| T-04 HOSPITAL_APPROVED/REJECTED bodies | `EmailTemplates.java` | `hospitalApprovedBody()`, `hospitalRejectedBody()` |
| T-05 DONATION_THANK_YOU body | `EmailTemplates.java` | `donationThankYouBody()` with next eligible date |
| T-06 COOLDOWN_ENDED body | `EmailTemplates.java` | `cooldownEndedBody()` |
| T-07 Unsubscribe endpoint | `UnsubscribeController.java` | Exists with Thymeleaf pages and HMAC token |
| T-08 HMAC tokens | `UnsubscribeTokenService.java` | HmacSHA256, already existed; processor now uses it |
| T-10 UNIQUE constraint | `V52__email_outbox_unique_constraint.sql` | `UNIQUE KEY uq_email_outbox_type_request_user` |
| T-11 Admin preview switch | `AdminEmailController.java` | `buildPreviewSubject()` now has all 14 EmailType cases |
| T-12 Email typo detection | `formValidation.js` + `DonorAccountStep.jsx` | Already existed, confirmed done |

**`EmailOutboxProcessor` rewritten cleanly:**
- Injects `UnsubscribeTokenService` (HMAC) instead of the old `secretKey.hashCode()` token
- Injects `HospitalRepository` to resolve real hospital names for `HOSPITAL_APPROVED`/`REJECTED`
- All 14 `EmailType` cases handled in `buildBody()` with no `default` fallback

**Frontend product-principle fixes:**
- `RequestTracker.jsx` — removed `canvas-confetti`, `celebrated` state, "Request Filled!" (exclamation), and "Thank you to all donors" copy. Replaced with calm informational banner.
- `NearbyRequests.jsx` — removed emoji symbols (`✓` `⚠` `⏱`) from request cards. Replaced with text labels.

### What was NOT done

| # | Item | Reason |
|---|------|--------|
| T-09 | Last donation date guard vs. `donation_records` | Product decision needed: what if self-reported > confirmed? |
| Test-01 to Test-18 | All lifecycle/email/gating integration tests | Shell is broken — cannot run `mvn -B test`. Tests remain in backlog. |
| F-04 | `+91` prefix display on phone input | Not verified this session — open |
| F-08 | Donor settings page content | Route exists; page content not verified |

### JPQL fix — evidence

**Bug:** `ORDER BY e.request.urgency DESC` throws at runtime on any `DONOR_WELCOME` row (null `request`).  
**Fix:** Changed to `LEFT JOIN e.request r ... ORDER BY CASE WHEN r.urgency = 'CRITICAL' THEN 0 WHEN r.urgency = 'URGENT' THEN 1 ELSE 2 END ASC`.  
**Test:** TEST BUG — Test-11 (priority ordering test) not yet written.

---

## How Tests Are Structured and How to Run Them (Prompt 6A)

### Overview
GoldenHour Lifelink uses a decoupled test architecture:
- **Backend (Spring Boot 3.2.1 / JUnit 5)**: Unit tests and Spring Boot integration tests running against a dedicated test database (`lifelink_test`).
- **Frontend (Vitest 5.0.5 / React 19 / JSDOM)**: Unit and component test suites utilizing a React 19 testing harness with automatic container cleanup and isolated execution.
- **Verification Pipeline**: Unified PowerShell script (`scripts/verify.ps1`) executing compile, backend test, frontend lint, frontend test, and frontend production build sequentially.

### How to Run Tests

1. **Full Verification Pipeline (Recommended before commit/push)**:
   - **In Windows Command Prompt (CMD)**:
     ```cmd
     scripts\verify.cmd
     ```
   - **In PowerShell**:
     ```powershell
     .\scripts\verify.ps1
     ```
   *(Note: `Select-String` and PowerShell cmdlets only work in PowerShell; from CMD always use `scripts\verify.cmd` or standard cmd tools).*
   Fails fast on any step and guarantees all layers are green.

2. **Frontend Stages via npm**:
   ```powershell
   cd frontend
   npm run verify
   ```
   Runs `check:test-config`, `oxlint`, `vitest run`, and `vite build` in order.

3. **Backend Tests Only**:
   ```powershell
   cd backend
   mvn -B test-compile
   mvn -B test
   ```
   To run a specific test class:
   ```powershell
   mvn -B test -Dtest=AcceptConcurrencyTest
   ```

4. **Frontend Tests Only**:
   ```powershell
   cd frontend
   npm test
   ```
   To run a specific test suite in watch mode:
   ```powershell
   npx vitest src/test/csvAndEmailAndAuth.test.jsx
   ```

5. **Frontend Production Build**:
   ```powershell
   cd frontend
   npm run build
   ```

---

## Test Invariants (Prompt 6A / 6B)

1. **Isolation of Test Context**: Spring Boot test profile (`application-test.properties`) runs exclusively against `jdbc:mysql://localhost:3306/lifelink_test`. Production data or schemas are never touched.
2. **Flyway Migration Strategy Uniqueness**: Production Flyway repair/migrate configurations (`FlywayConfig.java`) must be annotated with `@Profile("!test")` so they never collide with test-specific migration strategies.
3. **No Duplicate Bean Definitions**: `spring.main.allow-bean-definition-overriding=false` is enforced in both main and test profiles. Duplicate bean names fail fast at startup.
4. **BCrypt Speed Optimization**: `lifelink.security.bcrypt-strength=4` in test profile reduces password hashing cost by ~250x across 214+ tests while maintaining cryptographic password validation semantics.
5. **Disabled Scheduling in Tests**: `app.scheduling.enabled=false` prevents background schedulers (`@EnableScheduling` via `SchedulingConfig`) from interfering with concurrent test assertions.
6. **Vitest Runner Integrity**: Never import `defineConfig` from `vitest/config` in config files loaded by Vite 8; re-export `vite.config.js` or configure `test` within `vite.config.js`. Never place lifecycle hooks (`beforeEach`, `afterEach`) outside of `describe()` blocks in test files or at module root of `setup.js`.
7. **Zero Weakening Rule**: Never delete, skip (`@Disabled`, `it.skip`), or weaken assertions to achieve green test status. Genuine product bugs must be resolved in code; genuine test bugs must be documented in `docs/BUGS.md`.
8. **Enum and Seed Alignment**: Canonical enums such as `HospitalType` must match database schema constraints, registration form dropdowns, and seed test fixtures. Non-canonical values (e.g. `GENERAL`) are forbidden.

---

## OneDrive / Path Caveat & Migration Guide (Prompt 6B)

### Why OneDrive Causes Tooling Instability
When a repository resides under OneDrive with spaces in its path (e.g., `OneDrive/Desktop/Blood or Organ Donor System`):
1. **File Locks & Sync Latency**: OneDrive background sync actively locks transient build artifacts (`target/`, `node_modules/.vite/`), causing intermittent `EPERM` errors during test runs.
2. **Path Resolution**: Tools without quotes around `$PSScriptRoot` or `__dirname` can fail when encountering spaces.
3. **Slow I/O**: Cloud-synced folders suffer from significant I/O overhead on dependency-heavy operations (`npm ci`, `mvn test`).

### How to Relocate to `C:\dev\goldenhour` (Clean Local Environment)
If you wish to move your development working copy to a high-performance local directory outside OneDrive:
```cmd
REM 1. Create a local developer directory
mkdir C:\dev
cd /d C:\dev

REM 2. Clone or copy repository (preserving git history)
git clone "c:\Users\Mastan Shaik\OneDrive\Desktop\Blood or Organ Donor System" goldenhour
cd goldenhour

REM 3. Switch to feature branch
git checkout feature/realism

REM 4. Install clean dependencies
cd frontend
npm ci

REM 5. Verify local database schema and run verification pipeline
cd ..
scripts\verify.cmd
```

---

## Git Pre-Commit Hook (Prompt 5I Guard)

To prevent test compilation errors and lint failures from ever entering repository commits, install the committed pre-commit hook:

```bash
git config core.hooksPath .githooks
```

The hook (`.githooks/pre-commit`) automatically executes:
1. `mvn -q -B test-compile` in `backend` (verifying test and main sources compile cleanly)
2. `npm run lint` in `frontend` (verifying zero linter errors)

Any compilation or linter failure blocks `git commit` immediately.

