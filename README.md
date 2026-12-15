<div align="center">

# 🩸 GoldenHour

### Blood donor matching for the critical *golden hour*, when every minute counts

A full-stack platform that connects hospitals with nearby, eligible blood donors through location-based alerts, with donor, hospital and admin dashboards, a 3D map and an AI assistant.

**[🌐 Live Demo](https://goldenhour-blood-donor-matching-sys.vercel.app)** · **[🎥 Walkthrough Video](#-demo--screenshots)** · **[📖 Deployment Guide](docs/DEPLOY.md)**

[![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.1-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-8-646CFF?style=for-the-badge&logo=vite&logoColor=white)](https://vite.dev/)
[![TiDB](https://img.shields.io/badge/TiDB%20Cloud-MySQL%20compatible-DC150B?style=for-the-badge)](https://www.pingcap.com/tidb-cloud/)
[![MapLibre](https://img.shields.io/badge/MapLibre-3D%20Maps-396CB2?style=for-the-badge&logo=maplibre&logoColor=white)](https://maplibre.org/)
[![Gemini](https://img.shields.io/badge/Google-Gemini%20AI-4285F4?style=for-the-badge&logo=googlegemini&logoColor=white)](https://ai.google.dev/)
[![Docker](https://img.shields.io/badge/Docker-ready-2496ED?style=for-the-badge&logo=docker&logoColor=white)](https://www.docker.com/)

![Backend tests](https://img.shields.io/badge/backend%20tests-331-success)
![Frontend tests](https://img.shields.io/badge/frontend%20tests-190-success)
![Status](https://img.shields.io/badge/status-live%20demo-brightgreen)

</div>

> ⚠️ **Note:** the free-tier backend sleeps when idle, so the first request can take up to a minute. All hospital and donor data in the live demo is **synthetic**, for demonstration only. GoldenHour does not replace official blood bank systems or medical advice.

---

## 📑 Table of Contents

- [Overview](#-overview)
- [The Problem and the Solution](#-the-problem-and-the-solution)
- [Demo and Screenshots](#-demo--screenshots)
- [Features](#-features)
- [How Alerts Work](#-how-alerts-work)
- [Architecture](#-architecture)
- [Tech Stack](#-tech-stack)
- [Security and Privacy](#-security--privacy)
- [API Highlights](#-api-highlights)
- [Quick Start](#-quick-start)
- [Configuration](#-configuration)
- [Testing](#-testing)
- [Deployment](#-deployment)
- [Project Structure](#-project-structure)
- [Engineering Challenges](#-engineering-challenges)
- [Roadmap](#-roadmap)
- [Contributing](#-contributing)
- [Author](#-author)

---

## 🌟 Overview

GoldenHour is a production-style, end-to-end Java and React application built around **Ongole, Andhra Pradesh**. A verified hospital raises a blood request, and eligible donors nearby are alerted automatically. Alerts start close to the hospital and widen step by step, while each donor's contact details stay private until they accept.

It demonstrates:

- **Full-stack development**: React front end, Spring Boot REST backend, relational database with versioned migrations
- **Secure design**: JWT with refresh tokens, role-based access, admin two-factor login, audit logging
- **Real deployment**: Docker, Render, Vercel and TiDB Cloud, with environment validation and production safety checks
- **Applied AI**: a FAQ-first assistant that falls back to Gemini only when needed

---

## ❗ The Problem and the Solution

**The problem.** When a hospital urgently needs blood, the process is often phone calls and forwarded messages. Nobody knows who is nearby, eligible and available, and donors' privacy is an afterthought. The delay is the real risk.

**The solution.** GoldenHour automates the matching:

| Step | What happens |
|---|---|
| 1 | A **verified hospital** raises a request (blood group, units, urgency) |
| 2 | The system finds **eligible donors** (blood group, availability, donation cooldown, age and weight rules) |
| 3 | Donors are alerted in **widening waves** around the hospital |
| 4 | A donor **accepts or declines** in one tap |
| 5 | After acceptance, the hospital sees the donor's **contact details** |
| 6 | The hospital **confirms the donation** or marks a no-show |

---

## 📸 Demo & Screenshots

> Add your screenshots to `docs/screenshots/` using the file names below (see [docs/screenshots/README.md](docs/screenshots/README.md)).

| Donor dashboard (3D map) | Hospital dashboard |
|:--:|:--:|



Donor dashboard <img width="1920" height="1080" alt="Donor with 3D MAP" src="https://github.com/user-attachments/assets/44455705-442c-46e8-890f-954fe910a93c" />



Hospital dashboard <img width="1600" height="851" alt="Hospital Profile" src="https://github.com/user-attachments/assets/83971fdc-815c-4b51-959a-4f3865700062" /> 




| Admin console | Jaanu assistant |
|:--:|:--:|



Admin console <img width="1600" height="900" alt="Admin Profile" src="https://github.com/user-attachments/assets/65ee6246-1e91-4143-a5b6-040963d66726" />
 
 
 
 Jaanu assistant  <img  width="1600" height="900" alt="WhatsApp Image 2026-12-15 at 7 10 34 AM" src="https://github.com/user-attachments/assets/933c7baf-6be5-46ff-9f90-e1fc61f9182a" />  

🎥 **Walkthrough video:** _add link here_

---

## ✨ Features

### 🩸 Donor Dashboard
- **Eligibility check** that applies age (18 to 65), minimum weight and a donation cooldown (90 days for men, 120 days for women)
- **Alert radius** you control (1 to 50 km), so nobody is notified from further away than they choose
- **Availability toggle** and **quiet hours**, so alerts respect your time
- **Nearby requests and hospitals on a 3D map**, centred on Ongole
- **One-tap accept or decline**, then track every response
- **Donation history** with your last donation date
- **Privacy tools**: export or delete your data at any time
- **Contact privacy**: your phone and email are shared only after you accept

### 🏥 Hospital Dashboard
- **Create requests** by blood group, units needed and urgency level
- **Live response tracking**: donors traveling, waiting or declined
- **Confirm donations** or mark **no-shows**
- **Staff management** and notification settings
- **Hospital profile** with contact details, type (government, private, trust, blood bank, other) and 24x7 status
- **Verified-only posting**: a hospital cannot raise requests until an admin approves it

### 🛡️ Admin Console
- **Hospital verification**: review, approve, reject or suspend
- **Donor and request management** with search and filters
- **Controlled data access**: revealing a donor's details requires a recorded reason and is audit-logged
- **Audit log** of sensitive actions, plus step-up password confirmation
- **Two-factor login (TOTP)** with recovery codes
- **CSV import and export** with a preview before committing
- **Email operations**: outbox monitoring, retries, daily budget tracking
- **Chatbot oversight**: unanswered-questions queue, usage stats, health checks
- **AI usage controls**: daily token budget and enable/disable switches for Gemini and FAQ replies

### 🤖 Jaanu, the AI Assistant
*"Jaanu" means "dear one".* It helps users with eligibility questions, the donation process and how to use the app.

- **FAQ first:** answers from a curated knowledge base of 50 entries
- **Gemini fallback:** calls Google Gemini only when the FAQ cannot answer, and sends the question text only, never account data
- **Feedback loop:** users rate answers, and unanswered questions go to an admin review queue so the FAQ keeps improving
- **Cost control:** per-user rate limiting and a daily request cap
- **Safety:** clear medical disclaimer, and it always defers health decisions to medical staff

### 🗺️ 3D Map
- MapLibre GL with MapTiler vector tiles, 3D buildings from zoom 14, and tilt that flattens when you pan away from Ongole
- Verified **hospital markers** with details and an "Open in Google Maps" link
- Donor position with an **alert radius circle**
- Recenter and 2D/3D controls, with an automatic Leaflet fallback if WebGL is unavailable

---

## 📡 How Alerts Work

```mermaid
sequenceDiagram
    autonumber
    participant H as Hospital
    participant API as GoldenHour API
    participant D as Donors nearby
    H->>API: Raise request (blood group, units, urgency)
    API->>API: Match eligible donors (group, availability, cooldown, radius)
    API->>D: Wave 1: alert donors within 5 km
    Note over API,D: If still open, next wave every 2 minutes (configurable)
    API->>D: Wave 2: 10 km
    API->>D: Wave 3: 25 km
    D->>API: Accept or decline
    API->>H: Show response and release donor contact (accepted only)
    H->>API: Confirm donation or mark no-show
```

Wave distances and timing are configurable (`lifelink.matching.*`). A donor is alerted only if they are within **both** the current wave and **their own alert radius**.

---

## 🏗️ Architecture

```mermaid
flowchart LR
    U[Browser<br/>React + MapLibre] -->|HTTPS + WSS| V[Vercel<br/>static frontend]
    V -->|REST /api/v1| R[Render<br/>Spring Boot API in Docker]
    R -->|JDBC over TLS| T[(TiDB Cloud<br/>MySQL compatible)]
    R -->|transactional email| B[Brevo]
    R -->|AI fallback| G[Google Gemini]
    U -->|map tiles| M[MapTiler]
```

**Backend layers:** Controller → Service → Repository → Database, with DTOs for validation and mapping. Schema changes are versioned with Flyway (V1 to V64).

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite, React Router, MapLibre GL |
| Backend | Java 17, Spring Boot 3.2, Spring Security, Spring Data JPA (Hibernate), Flyway |
| Database | TiDB Cloud (MySQL-compatible); MySQL 8 for local development |
| AI | Google Gemini (model set by environment variable) with a FAQ-first design |
| Email | Brevo transactional email API with an outbox and daily budget |
| Maps | MapTiler vector tiles, OpenStreetMap data |
| Bot protection | Cloudflare Turnstile (optional) |
| Deployment | Docker, Render (API), Vercel (web), TiDB Cloud (database) |
| Quality | JUnit and Spring Boot Test, Vitest, ESLint, secret scanning in the build |

---

## 🔐 Security & Privacy

| Area | What is implemented |
|---|---|
| Authentication | JWT access tokens and rotating refresh tokens |
| Authorization | Role-based access: `DONOR`, `REQUESTER` (hospital), `ADMIN` |
| Passwords | BCrypt hashing (strength 12) |
| Admin accounts | TOTP two-factor login with recovery codes, step-up confirmation for sensitive actions |
| Donor privacy | Contact details released only after acceptance; admin access needs a recorded reason and is audit-logged |
| Abuse protection | Rate limiting on sensitive endpoints, optional Turnstile bot protection |
| Transport | HTTPS everywhere, TLS to the database |
| Browser hardening | Strict CORS allowlist, Content-Security-Policy, HSTS and related security headers |
| Production safety | Startup guard that refuses unsafe settings (localhost origins, demo logins, auto-verify); Swagger disabled; no secrets in the repository |
| Data rights | Donors can export or delete their data |

Please report vulnerabilities privately. See [SECURITY.md](SECURITY.md).

---

## 🔗 API Highlights

All endpoints are under `/api/v1`. Interactive docs (Swagger) are available in local development only.

| Group | Examples |
|---|---|
| Auth | `POST /auth/register/donor` · `POST /auth/register/hospital` · `POST /auth/login` · `POST /auth/refresh` · `POST /auth/password/forgot` |
| Donor | `GET /donors/me` · `PUT /donors/me/alert-radius` · `PUT /donors/me/availability` · `GET /donors/me/export` |
| Requests | `POST /requests` · `GET /requests/nearby` · `POST /requests/{id}/accept` · `POST /requests/{id}/responses/{rid}/confirm-donation` |
| Hospitals | `GET /hospitals/nearby` · `GET /hospitals/me` · `PUT /hospitals/me/settings` |
| Admin | `GET /admin/stats` · `POST /admin/hospitals/{id}/verify` · `GET /admin/audit` · `POST /admin/import/{type}/preview` |
| Assistant | `POST /chat` · `POST /chat/feedback` · `GET /faq` |

---

## ⚡ Quick Start

### Prerequisites
Java 17, Maven 3.9+, Node.js 22+, MySQL 8+, Git

### 1. Clone
```bash
git clone https://github.com/MASTAN45/goldenhour-blood-donor-matching-System.git
cd goldenhour-blood-donor-matching-System
```

### 2. Database
```sql
CREATE DATABASE lifelink CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
Create a database user for it. Flyway creates all tables on the first start.

### 3. Backend
Create `backend/.env` (never commit it) with at least your database credentials:
```properties
DB_URL=jdbc:mysql://localhost:3306/lifelink?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
DB_USERNAME=your_db_user
DB_PASSWORD=your_db_password
```
```bash
cd backend
mvn spring-boot:run
```
API: http://localhost:8080 · Health: http://localhost:8080/actuator/health

### 4. Frontend
Create `frontend/.env`:
```properties
VITE_API_URL=http://localhost:8080/api/v1
VITE_MAP_PROVIDER=maptiler
VITE_MAP_API_KEY=your_maptiler_key
```
```bash
cd frontend
npm ci
npm run dev
```
App: http://localhost:5173

> Without a MapTiler key, the map falls back to a basic Leaflet view. Without a Gemini key, Jaanu still answers from the FAQ.

---

## ⚙️ Configuration

Full reference: [docs/ENVIRONMENT.md](docs/ENVIRONMENT.md). Key production variables for the backend:

| Variable | Purpose |
|---|---|
| `DB_HOST` `DB_PORT` `DB_NAME` `DB_USER` `DB_PASSWORD` | Database connection (TLS on by default) |
| `JWT_SECRET` · `APP_SECRET_KEY` | Token signing and HMAC secrets (32 random bytes, hex) |
| `ADMIN_TOTP_ENCRYPTION_KEY` | Encrypts admin 2FA secrets (set once, don't change later) |
| `ADMIN_EMAIL` · `ADMIN_INITIAL_PASSWORD` | Creates the first admin on startup (12+ characters) |
| `FRONTEND_URL` · `CORS_ALLOWED_ORIGINS` · `APP_BASE_URL` | Exact HTTPS URL of the deployed frontend |
| `BREVO_API_KEY` · `MAIL_FROM_EMAIL` | Transactional email |
| `GEMINI_API_KEY` · `GEMINI_MODEL` | Optional AI fallback |
| `SEED_ENABLED` · `DEMO_LOGINS_ENABLED` · `HOSPITAL_AUTO_VERIFY` | Keep all `false` in production |

Frontend: `VITE_API_URL`, `VITE_WS_URL`, `VITE_MAP_PROVIDER`, `VITE_MAP_API_KEY`.

---

## 🧪 Testing

```bash
# Backend (JUnit + Spring Boot Test)
cd backend && mvn test

# Frontend (Vitest, lint, production build)
cd frontend && npm test && npm run lint && npm run build
```

| Suite | Count |
|---|---|
| Backend | 331 tests |
| Frontend | 190 passing, 3 skipped |

One backend rate-limit test depends on an external geocoding service and can fail without network access.

---

## 🚀 Deployment

Production runs on **Render** (Docker backend), **Vercel** (frontend) and **TiDB Cloud** (database).

| Service | Setting |
|---|---|
| Render | Root directory `backend`, runtime Docker, health check `/actuator/health`, US region |
| Vercel | Root directory `frontend`, set `VITE_API_URL` and `VITE_WS_URL` |
| TiDB Cloud | MySQL-compatible serverless instance, TLS required |

Full runbook: [docs/DEPLOY.md](docs/DEPLOY.md)

---

## 📂 Project Structure

```text
goldenhour/
├── backend/                     # Spring Boot API
│   ├── src/main/java/com/lifelink/
│   │   ├── controller/          # REST endpoints
│   │   ├── service/             # Business logic (matching, email, AI usage)
│   │   ├── repository/          # Spring Data JPA
│   │   ├── entity/ · dto/       # Persistence models and API contracts
│   │   ├── security/            # JWT, filters, rate limiting
│   │   ├── chat/                # Jaanu: FAQ engine, Gemini client
│   │   └── config/              # Production startup guard, Flyway
│   └── src/main/resources/db/migration/   # Flyway migrations (V1 to V64)
├── frontend/                    # React + Vite app
│   └── src/ (components, pages, lib, config)
├── docs/                        # DEPLOY.md, ENVIRONMENT.md, screenshots/
├── CONTRIBUTING.md · SECURITY.md
└── README.md
```

---

## 🧠 Engineering Challenges

Real problems found while moving from a local setup to a live deployment:

| Challenge | Resolution |
|---|---|
| **"MySQL-compatible" is not MySQL.** Several Flyway migrations failed on TiDB (stored generated columns, chained `ALTER TABLE`, column positioning) | Rewrote the affected statements as virtual columns and single-change `ALTER`s, keeping the schema's behavior |
| Gemini returned *"location not supported"* from an Asia-region server | Traced it to the server region and moved the backend to a supported US region |
| A Content-Security-Policy mismatch blocked every login after the backend URL changed | Hardcoded the origin and added a build-time check that fails if the API host isn't in the policy |
| A hidden byte-order mark broke a Java build | Added a pre-push scan for BOMs in source files |
| Entity mappings drifted from the TiDB schema | Aligned column definitions and kept Hibernate in `validate` mode so mismatches fail fast |

---

## 🗺️ Roadmap

- [x] Donor, hospital and admin dashboards
- [x] Wave-based alerts with eligibility rules
- [x] 3D map with verified hospital markers
- [x] FAQ-first AI assistant with admin review queue
- [x] Admin 2FA, audit log, CSV import/export
- [x] Live deployment (Render + Vercel + TiDB Cloud)
- [ ] Request markers with clustering and a map legend
- [ ] Frontend map tests and end-to-end tests
- [ ] SMS or push notifications
- [ ] Multi-city support beyond Ongole

---

## 🤝 Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) for setup, testing and pull request guidelines.

---

## 👨‍💻 Author

**Shaik Mastan Vali**
Java Full-Stack Developer, java Backend Developer and Software Engineer  · open to opportunities

🔗 LinkedIn: [Shaik Mastan Vali]((https://www.linkedin.com/in/mastanshaik1))
✉️ Email: shaikmastanvali0823@gmail.com
💻 GitHub: [@MASTAN45](https://github.com/MASTAN45)

---

## 📄 License

_License to be added._ See [LICENSE](LICENSE) once published.

---

## 🙏 Acknowledgements

[MapTiler](https://www.maptiler.com/) · [OpenStreetMap](https://www.openstreetmap.org/) contributors · [MapLibre GL JS](https://maplibre.org/) · [Google Gemini](https://ai.google.dev/) · [Brevo](https://www.brevo.com/) · [TiDB Cloud](https://www.pingcap.com/tidb-cloud/)

<div align="center">

**Built with ❤️ in Ongole to save lives in the golden hour**

⭐ If this project helped or inspired you, please star the repository.

<!-- </div><img width="1920" height="1080" alt="Screenshot 2026-12-15 084159" src="https://github.com/user-attachments/assets/0ec16f97-ecce-426b-bdcb-f36d6de9affd" /> -->
