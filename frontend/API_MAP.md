# LifeLink API Map (Verified Against Backend Source)

> **Audited**: 2026-10-13 against Spring Boot 3 backend at `backend/src/main/java/com/lifelink/`
> **Base URL**: `http://localhost:8080/api/v1`
> **Auth**: JWT Bearer token in `Authorization` header. Refresh via `/auth/refresh`.

---

## Auth Endpoints (`/api/v1/auth`) — PUBLIC

| Method | Path | Request Body | Response | Notes |
|--------|------|-------------|----------|-------|
| POST | `/auth/login` | `{ email, password }` | `AuthResponse` | Returns accessToken, refreshToken, userId, email, role |
| POST | `/auth/register/donor` | `RegisterDonorRequest` | `AuthResponse` (201) | See fields below |
| POST | `/auth/register/hospital` | `RegisterHospitalRequest` | `AuthResponse` (201) | Hospital role is `REQUESTER` |
| POST | `/auth/refresh` | `{ refreshToken }` | `AuthResponse` | Returns new tokens + user info |
| POST | `/auth/logout` | `{ refreshToken }` | 204 No Content | Deletes refresh token |

### AuthResponse
```json
{ "accessToken": "...", "refreshToken": "...", "userId": 1, "email": "...", "role": "DONOR|REQUESTER|ADMIN" }
```

### RegisterDonorRequest
```json
{
  "email": "@Email @NotBlank",
  "password": "@NotBlank @Size(min=8, max=100)",
  "phone": "@NotBlank @Pattern(^[0-9+\\- ]{8,20}$)",
  "fullName": "@NotBlank",
  "dateOfBirth": "LocalDate @Past",
  "gender": "MALE|FEMALE|OTHER",
  "bloodGroup": "A_POSITIVE|A_NEGATIVE|B_POSITIVE|B_NEGATIVE|AB_POSITIVE|AB_NEGATIVE|O_POSITIVE|O_NEGATIVE",
  "weightKg": "@DecimalMin(30.0) @DecimalMax(200.0)",
  "healthDeclarationOk": "boolean",
  "lastDonationDate": "LocalDate @PastOrPresent (optional)"
}
```

### RegisterHospitalRequest
```json
{
  "email": "@Email @NotBlank",
  "password": "@NotBlank @Size(min=8, max=100)",
  "phone": "@NotBlank @Pattern(^[0-9+\\- ]{8,20}$)",
  "name": "@NotBlank",
  "registrationNo": "@NotBlank (unique)",
  "address": "@NotBlank",
  "city": "@NotBlank",
  "state": "String (optional)",
  "latitude": "@NotNull Double",
  "longitude": "@NotNull Double",
  "emergencyContact": "String (optional)"
}
```

---

## Donor Endpoints (`/api/v1/donors`) — Role: DONOR

| Method | Path | Request Body | Response | Notes |
|--------|------|-------------|----------|-------|
| GET | `/donors/me` | — | `DonorView` | Full profile |
| PUT | `/donors/me/location` | `{ latitude, longitude }` | `DonorView` | Updates saved location |
| PUT | `/donors/me/availability` | `{ available }` | `DonorView` | Toggle availability |
| PUT | `/donors/me/last-donation` | `{ lastDonationDate }` | `DonorView` | ISO date string |
| PUT | `/donors/me/health-declaration` | `{ accepted }` | `DonorView` | Health declaration |
| GET | `/donors/me/responses` | — | `List<DonorResponseView>` | **⚠️ ADDED BY US** |

### DonorView
```json
{
  "fullName": "string",
  "bloodGroup": "A_POSITIVE|...",
  "available": true,
  "healthDeclarationOk": true,
  "locationConsent": true,
  "latitude": 15.5057,
  "longitude": 80.0499,
  "lastDonationDate": "2025-01-15",
  "nextEligibleDate": "2025-04-15",
  "eligibleNow": true,
  "eligibilityIssues": [],
  "reliabilityScore": 100
}
```

### DonorResponseView (NEW — added by us)
```json
{
  "responseId": 1,
  "requestId": 10,
  "hospitalName": "Government General Hospital",
  "bloodGroup": "O_NEGATIVE",
  "urgency": "CRITICAL",
  "status": "ACCEPTED|DECLINED|NOTIFIED|AUTO_CLOSED|CONFIRMED_DONATED|NO_SHOW|TIMEOUT",
  "distanceKm": 2.3,
  "respondedAt": "2026-10-13T10:30:00",
  "requestStatus": "OPEN|PARTIALLY_FILLED|FILLED|FULFILLED|EXPIRED|CANCELLED",
  "expiresAt": "2026-10-14T10:00:00"
}
```

---

## Request Endpoints (`/api/v1/requests`)

| Method | Path | Role | Request Body | Response | Notes |
|--------|------|------|-------------|----------|-------|
| POST | `/requests` | REQUESTER | `CreateRequest` | `MineView` (201) | Hospital creates blood request |
| GET | `/requests/nearby` | DONOR | — | `List<NearbyView>` | Active requests near donor |
| GET | `/requests/mine` | REQUESTER | — | `List<MineView>` | Hospital's own requests |
| GET | `/requests/{id}` | REQUESTER | — | `TrackerView` | Live tracker with donor responses |
| PATCH | `/requests/{id}/cancel` | REQUESTER | — | `MineView` | Cancel a request |
| POST | `/requests/{id}/accept` | DONOR | — | `AcceptResult` | Donor accepts |
| POST | `/requests/{id}/decline` | DONOR | — | 204 No Content | Donor declines |

### CreateRequest
```json
{
  "bloodGroup": "O_NEGATIVE",
  "units": 3,
  "urgency": "CRITICAL|URGENT|ROUTINE",
  "patientName": "Patient Name",
  "component": "WHOLE_BLOOD|PLATELETS|PLASMA|RBC (optional)",
  "notes": "string (optional, max 500)",
  "latitude": 15.505,
  "longitude": 80.033
}
```

### NearbyView
```json
{
  "requestId": 1,
  "hospitalName": "Government General Hospital",
  "hospitalCity": "Ongole",
  "hospitalLatitude": 15.505,
  "hospitalLongitude": 80.033,
  "bloodGroup": "O_NEGATIVE",
  "unitsNeeded": 3,
  "unitsAccepted": 1,
  "urgency": "CRITICAL",
  "status": "OPEN|PARTIALLY_FILLED",
  "expiresAt": "2026-10-14T05:00:00",
  "distanceKm": 2.3,
  "myStatus": "NOTIFIED|ACCEPTED|DECLINED|AUTO_CLOSED|..."
}
```
> ⚠️ `hospitalLatitude` and `hospitalLongitude` were **ADDED BY US** to the backend DTO.

### MineView (Hospital's own requests)
```json
{
  "id": 1,
  "bloodGroup": "O_NEGATIVE",
  "unitsNeeded": 3,
  "unitsAccepted": 1,
  "urgency": "CRITICAL",
  "status": "OPEN|PARTIALLY_FILLED|FILLED|FULFILLED|EXPIRED|CANCELLED",
  "expiresAt": "2026-10-14T05:00:00",
  "currentRadiusKm": 10,
  "donorsNotified": 15,
  "accepted": 1,
  "declined": 3
}
```

### AcceptResult
```json
{ "status": "ACCEPTED", "position": 2, "of": 3 }
```
> On 409: returns `ApiError` JSON: `{ "timestamp": "...", "status": 409, "code": "REQUEST_ALREADY_FILLED", "message": "..." }`

### TrackerView
```json
{
  "summary": { /* MineView */ },
  "responses": [
    {
      "donorLabel": "Donor #1",
      "bloodGroup": "O_NEGATIVE",
      "status": "ACCEPTED|NOTIFIED|DECLINED|...",
      "distanceKm": 2.3,
      "donorName": "Revealed only if ACCEPTED/CONFIRMED_DONATED",
      "donorPhone": "Revealed only if ACCEPTED/CONFIRMED_DONATED"
    }
  ]
}
```

---

## Notification Endpoints (`/api/v1/notifications`) — Authenticated

| Method | Path | Request Body | Response | Notes |
|--------|------|-------------|----------|-------|
| GET | `/notifications` | — | `List<NotificationView>` | All notifications |
| GET | `/notifications/unread-count` | — | `{ "unread": 5 }` | Count only |
| PATCH | `/notifications/{id}/read` | — | 204 No Content | Mark as read |

### NotificationView
```json
{ "id": 1, "title": "...", "message": "...", "requestId": 10, "read": false, "createdAt": "..." }
```

---

## Geo Endpoints (`/api/v1/geo`) — PUBLIC

| Method | Path | Params | Response | Notes |
|--------|------|--------|----------|-------|
| GET | `/geo/search` | `?q=Ongole` | `List<Place>` | Forward geocoding (Nominatim) |
| GET | `/geo/reverse` | `?lat=15.5&lon=80.0` | `Place` | Reverse geocoding |

### Place
```json
{ "label": "Ongole, Andhra Pradesh", "latitude": 15.5057, "longitude": 80.0499 }
```

---

## Enums Reference

| Enum | Values |
|------|--------|
| Role | `DONOR`, `REQUESTER`, `ADMIN` |
| BloodGroup | `A_POSITIVE`, `A_NEGATIVE`, `B_POSITIVE`, `B_NEGATIVE`, `AB_POSITIVE`, `AB_NEGATIVE`, `O_POSITIVE`, `O_NEGATIVE` |
| BloodComponent | `WHOLE_BLOOD`, `PLATELETS`, `PLASMA`, `RBC` |
| Gender | `MALE`, `FEMALE`, `OTHER` |
| Urgency | `CRITICAL`, `URGENT`, `ROUTINE` (**NOT** `PLANNED`) |
| RequestStatus | `OPEN`, `PARTIALLY_FILLED`, `FILLED`, `FULFILLED`, `EXPIRED`, `CANCELLED` |
| DonorResponseStatus | `NOTIFIED`, `ACCEPTED`, `DECLINED`, `AUTO_CLOSED`, `CONFIRMED_DONATED`, `NO_SHOW`, `TIMEOUT` |

---

## Error Responses

All errors return `ApiError` JSON:
```json
{
  "timestamp": "2026-10-13T10:00:00Z",
  "status": 409,
  "code": "REQUEST_ALREADY_FILLED",
  "message": "This request has already been filled",
  "details": {}
}
```

Specific codes:
- **409** `REQUEST_ALREADY_FILLED` — request fully filled, donor was too late
- **409** `OPTIMISTIC_LOCK` — concurrent modification
- **400** validation errors include `details` map with field-level messages
- **401** — unauthenticated (empty body, `HttpStatusEntryPoint`)
- **403** — forbidden (empty body for unknown paths)

---

## Backend Changes Made (Minimal)

### (a) Added `hospitalLatitude`/`hospitalLongitude` to `NearbyView`
- File: `RequestDtos.java` — added two Double fields
- File: `RequestService.java` — populated from `request.getHospital().getLatitude()/getLongitude()`

### (b) Added donor response history endpoint
- File: `DonorController.java` — added `GET /donors/me/responses`
- File: `RequestDtos.java` — added `DonorResponseView` record
- File: `RequestService.java` — added `donorResponses(Long donorId)` method
- File: `DonorResponseRepository.java` — added `findByDonor_IdOrderByIdDesc(Long donorId)`

### (c) CORS
- Already configured in `application.properties`: `cors.origins=http://localhost:5173`
- No change needed.

---

## Seed Data (Demo Logins)

| Role | Email | Password | Notes |
|------|-------|----------|-------|
| Admin | admin@lifelink.test | Admin@123 | Role: ADMIN |
| Hospital 1 | hospital1@lifelink.test | Hospital@123 | Role: REQUESTER, Government General Hospital |
| Hospital 2..8 | hospital2..8@lifelink.test | Hospital@123 | Various Ongole hospitals |
| Donor 1..8 | donor1..8@lifelink.test | Donor@123 | O_NEGATIVE universal donors, near hospitals |
| Donor 9..120 | donor9..120@lifelink.test | Donor@123 | Various blood groups, spread across Ongole |

### Pre-seeded Requests
1. Hospital 1: O_NEGATIVE, 3 units, CRITICAL (expires +6h)
2. Hospital 2: B_POSITIVE, 2 units, URGENT (expires +24h)
