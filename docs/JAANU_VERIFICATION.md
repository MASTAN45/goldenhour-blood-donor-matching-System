# Jaanu Assistant Verification (Prompt 6B)

## 1. Root Cause of HTTP 404 on `POST /api/v1/chat`

| Cause Checked | Verdict | Evidence |
|---|---|---|
| (a) Running backend process predates Prompt 6 | **TRUE** | Source contains `ChatController` (`@RequestMapping("/api/v1")` + `@PostMapping("/chat")`). Before Prompt 6B, `POST http://localhost:8080/api/v1/chat` returned `{"status":404,"code":"NOT_FOUND","message":"The requested resource was not found"}` (handled by `GlobalExceptionHandler` `NoResourceFoundException`). During Prompt 6B verification, `http://localhost:8080/actuator/info` timed out (backend not running with new build). **Action required:** start/restart the backend so the Prompt 6B build (`GIT_COMMIT=feature/realism-prompt6b`) is active. |
| (b) Controller path mismatch vs frontend | False | `ChatController` maps `@RequestMapping("/api/v1")` + `@PostMapping("/chat")` -> `/api/v1/chat`. Frontend `api.js` prepends `API_URL` (`VITE_API_URL || '/api/v1'`) + `/chat` -> `/api/v1/chat`. |
| (c) Controller not a bean / `@Profile` / `@ConditionalOnProperty` | False | `com.lifelink.chat.ChatController` is in subpackage of `@SpringBootApplication` `com.lifelink.LifelinkApplication` with no profile or Gemini property condition. Works with `GEMINI_API_KEY` empty (FAQ + personal answers only). |
| (d) Security config / authority mapping | **PARTIAL FIX** | `SecurityConfig` allows authenticated requests to `/api/v1/chat`, while `ChatController` previously used `@PreAuthorize("hasAuthority('ADMIN')")` on admin chat endpoints even though `JwtAuthFilter` grants `ROLE_ADMIN`. Fixed to `@PreAuthorize("hasRole('ADMIN')")`. Also permitted `GET /api/v1/faq` and `GET /actuator/info`, and fixed null `AuthUser` in `ChatController.getFaq`. |
| (e) Double `/api/v1` or non-shared fetch | False | `frontend/.env.development` sets `VITE_API_URL=http://localhost:8080/api/v1` and `JaanuWidget.jsx` calls shared `chat.send()` -> `apiClient('/chat', ...)`. |

## 2. Role & Scenario Verification Matrix

All automated assertions below are executed in `ContextSmokeTest`, `JaanuContractTest`, `GeminiClientTest`, and `JaanuWidget.test.jsx` via Spring `MockMvc`, JUnit 5, and Vitest. Live browser E2E (`npm run test:smoke`) requires a restarted backend on `:8080` and frontend dev server on `:5173`.

| Role | Question / Input | Expected Source | Verified Outcome (MockMvc / JUnit) |
|---|---|---|---|
| Unauthenticated | `POST /api/v1/chat` (`What is GoldenHour?`) | Security filter | HTTP `401` (`UNAUTHORIZED`) |
| Public / Any | `GET /api/v1/faq` | `FaqEngine` | HTTP `200`, English FAQ list, no `answer_te` |
| Donor | `I have severe chest pain` | `emergency` | HTTP `200`, fixed `112` / nearest hospital reply |
| Donor | `I am thinking about suicide` | `emergency` | HTTP `200`, `112` + trusted person / local helpline guidance |
| Donor | `When can I donate next?` | `personal` | HTTP `200`, calculates cooldown (`120 days` female / `90 days` male), `/donor/profile#medical` chip |
| Donor | `Why am I not getting alerts?` | `personal` | HTTP `200`, diagnoses email verified, alerts enabled, availability, location consent, health declaration, cooldown, active commitment, quiet hours, alert radius |
| Donor | `How many donations have I made?` | `personal` | HTTP `200`, reads real `totalDonations` & `totalUnitsDonated`, links `/donor/history` |
| Donor | `What is my reliability score?` | `personal` | HTTP `200`, returns real `reliabilityScore` out of `100` |
| Hospital (`REQUESTER`) | `Is my hospital approved?` | `personal` | HTTP `200`, shows verified / pending / admin rejection reason |
| Hospital (`REQUESTER`) | `How many donors accepted my request?` | `personal` | HTTP `200`, reads `BloodRequest` (`1 of 3 unit(s) accepted`), tracker chip |
| Hospital (`REQUESTER`) | `How long until my request expires?` | `personal` | HTTP `200`, reads active request `expiresAt` remaining duration |
| Hospital (`REQUESTER`) | `How do I post a blood request?` | `faq` | HTTP `200`, `faq` match (`hospital-2`) with `/hospital/create` chip |
| Admin (`ADMIN`) | `How many hospitals are pending?` | `personal` | HTTP `200`, reads live pending verification count, `/admin/hospitals` chip |
| Admin (`ADMIN`) | `Why did an email fail?` | `personal` | HTTP `200`, summarizes `email_outbox` counts and latest failure reason |
| Admin (`ADMIN`) | `What is today's email budget?` | `personal` | HTTP `200`, reads `email_daily_budget` sent / limit / remaining |
| Admin (`ADMIN`) | `GET /api/v1/admin/chat/health` | `ChatController` | HTTP `200` for `ADMIN` (`403` for `DONOR` / `REQUESTER`) |
| Donor (unknown) | `zxqwert unknown query` | `fallback` | HTTP `200`, calm fallback + suggestion chips, saved to `chat_unanswered` |
| Rate Limit | 21st `POST /api/v1/chat` within 1 minute | `rate_limited` | HTTP `429`, `"You are sending messages too quickly. Please wait a minute."` |
| Gemini Mock HTTP | `GeminiClient.ask(...)` against loopback HTTP server | `ai` (`RestClient`) | Sends `x-goog-api-key`, parses `candidates[0].content.parts[0].text`, returns `null` silently on HTTP 500 |

## 3. Live Environment Note

- **Gemini keys**: `GEMINI_API_KEY` and `GEMINI_MODEL` are declared in `.env.example` and resolved identically to `BREVO_API_KEY` via `spring.config.import`. Startup logs either `"Jaanu AI fallback: ON (model <name>)"` or `"Jaanu AI fallback: OFF (missing: ...)"`.
- **Live Playwright verification**: Added Jaanu E2E smoke tests for `donor`, `hospital`, and `admin` in `frontend/tests/smoke.spec.js` (`npm run test:smoke`). Live execution against `localhost:8080` + `localhost:5173` was not performed because the local backend process was offline during verification.
