<div align="center">

# ?? GoldenHour

**Connect blood donors with hospitals in the critical "golden hour" when every minute matters**

[![Java](https://img.shields.io/badge/Java-17-orange?logo=java)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.1-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-19.2-blue?logo=react)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-8.3-646CFF?logo=vite)](https://vite.dev/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)
[![MapLibre](https://img.shields.io/badge/MapLibre-GL-396CB2?logo=openstreetmap)](https://maplibre.org/)
[![Docker](https://img.shields.io/badge/Docker-ready-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)
[![Tests](https://img.shields.io/badge/tests-524%20passing-success)]()

[Features](#-features) • [Architecture](#-architecture) • [Tech Stack](#-tech-stack) • [Getting Started](#-getting-started) • [Deployment](#-deployment) • [Contributing](#-contributing)

</div>

---

## ?? Why GoldenHour

### The Problem
In medical emergencies, the first hour—the "golden hour"—is critical. Finding blood donors quickly can be challenging:
- Hospitals struggle to reach eligible donors in their area
- Donors don't know when they're needed nearby
- Manual coordination wastes precious time

### The Solution
GoldenHour connects hospitals with nearby eligible blood donors in real-time:
- **Instant Alerts**: Donors receive notifications when needed within their alert radius
- **3D Map View**: Visual location awareness with hospital markers and terrain
- **Smart Matching**: Automatic blood type and location-based matching
- **Response Tracking**: Hospitals see donor responses in real-time

### Who It's For
- **?? Donors**: Register once, help save lives when you're available
- **?? Hospitals**: Create requests, track responses, confirm donations
- **?? Admins**: Verify hospitals, monitor platform health, manage users

---

## ? Features

### ?? For Donors
- ? **Eligibility Check**: Interactive wizard with automatic eligibility calculation
- ?? **Alert Radius**: Set your preferred notification distance (1-50 km)
- ??? **Nearby Requests**: View active requests on a 3D terrain map with hospital markers
- ?? **Real-time Alerts**: Email notifications when blood is needed nearby
- ?? **Quick Response**: Accept or decline with one tap
- ?? **Donation History**: Track your contributions and last donation date
- ?? **Availability Toggle**: Pause alerts when you're not available
- ?? **Privacy**: Contact details shared only after you accept a request

### ?? For Hospitals
- ?? **Request Creation**: Specify blood type, units, urgency, and reach window
- ?? **Response Dashboard**: See donor responses in real-time (traveling, waiting, declined)
- ? **Donation Confirmation**: Mark donations as fulfilled or no-show
- ?? **Automated Emails**: Donors notified automatically on request creation
- ?? **Hospital Profile**: Contact details, type (govt/private/blood bank/NGO), city

### ?? For Admins
- ? **Hospital Verification**: Approve or reject hospital registrations
- ?? **Platform Stats**: Dashboard with key metrics (donors, hospitals, requests, responses)
- ?? **Two-Factor Auth**: TOTP-based 2FA with recovery codes
- ?? **CSV Import**: Bulk import donors and hospitals with preview
- ?? **CSV Export**: Download platform data for analysis
- ?? **Email Management**: Monitor outbox, retry failed emails, check daily budget

### ?? Jaanu AI Assistant
- ?? **FAQ-First**: Instant answers from curated knowledge base
- ?? **Gemini Fallback**: Google Gemini 1.5 Flash for complex queries
- ?? **Medical Disclaimer**: Clear warnings that eligibility answers are informational only

---

## ?? Getting Started

### Prerequisites

- **Java 17** (OpenJDK recommended)
- **Maven 3.9+**
- **Node.js 22+** (see `frontend/.nvmrc`)
- **MySQL 8.0+**
- **Git**

### Backend Setup

```bash
cd backend
mvn spring-boot:run
```

Backend runs on **http://localhost:8080**. See [docs/ENVIRONMENT.md](docs/ENVIRONMENT.md) for environment variables.

### Frontend Setup

```bash
cd frontend
npm ci
npm run dev
```

Frontend runs on **http://localhost:5173**.

---

## ?? Testing

**Backend**: `cd backend && mvn test` (331 tests pass)
**Frontend**: `cd frontend && npm test` (193 tests pass)
**Linting**: `cd frontend && npm run lint`

---

## ?? Deployment

GoldenHour deploys to **Render** (backend) + **Vercel** (frontend).

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy)

**Full deployment guide**: [docs/DEPLOY.md](docs/DEPLOY.md)
**Environment variables**: [docs/ENVIRONMENT.md](docs/ENVIRONMENT.md) (40+ backend, 11 frontend)

---

## ?? Security

- ? JWT access + refresh tokens
- ? BCrypt password hashing (strength 12)
- ? Admin 2FA with TOTP
- ? Role-based access (DONOR, REQUESTER, ADMIN)
- ? CORS allowlist
- ? Swagger disabled in production

See [SECURITY.md](SECURITY.md) for vulnerability reporting.

---

## ?? Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for development setup, testing, and PR guidelines.

---

## ?? License

**License: To be added**

---

## ?? Acknowledgements

- [MapTiler](https://www.maptiler.com/) for map tiles
- [OpenStreetMap](https://www.openstreetmap.org/) contributors
- [MapLibre GL JS](https://maplibre.org/) for 3D maps
- [Google Gemini](https://deepmind.google/technologies/gemini/) for AI

---

<div align="center">

**Made with ?? to save lives in the golden hour**

</div>
