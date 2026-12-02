# Frontend TODO - Remaining Implementation

## STAGE 1: Realistic Accounts (PARTIAL - needs completion)

### Login Page ✅ DONE
- Show/hide password ✅
- Inline validation ✅  
- Field-level error display ✅
- Network error handling ✅
- Demo buttons conditional on VITE_SHOW_DEMO_LOGINS ✅
- Register link ✅

### Register Page ❌ NEEDS IMPLEMENTATION
File: `src/pages/Register.jsx`

**Structure:**
1. Choice screen: "Register as Donor" vs "Register as Hospital" buttons
2. Donor wizard (4 steps):
   - Step 1: email, password (with show/hide), phone (format: digits/+/-/spaces, 8-20 chars)
   - Step 2: fullName, dateOfBirth (date picker, must be past), gender (MALE/FEMALE/OTHER radio), weightKg (number input 30-200), bloodGroup (8 tiles: A+, A-, B+, B-, AB+, AB-, O+, O-)
   - Step 3: lastDonationDate (date picker or "Never donated" checkbox), healthDeclarationOk (checkbox with plain text: "I confirm I am in good health and eligible to donate blood")
   - Step 4: LocationPicker component (see below)
   - Submit: call `auth.registerDonor()`, save tokens, then PUT location if one was set, navigate to /donor
3. Hospital form (single page):
   - email, password, phone, name, registrationNo, address, city, state (optional), emergencyContact (optional)
   - LocationPicker
   - Submit: call `auth.registerHospital()`, handle 403 "not verified yet" → show friendly "Awaiting verification" screen with icon
4. Validation: all field-level errors from API (400 status details{}) displayed under inputs
5. Map HOSPITAL role to REQUESTER in AuthContext after registration

### LocationPicker Component ❌ NEEDS IMPLEMENTATION
File: `src/components/LocationPicker.jsx`

**Four methods (tabs or buttons):**
1. **Current location**: `navigator.geolocation.getCurrentPosition()`, handle denied/timeout with friendly errors
2. **Search address**: Input + "Search" button (NOT on keystroke), calls `geo.search(q)`, shows up to 5 results as clickable cards, user picks one
3. **Pick on map**: react-leaflet MapContainer with OpenStreetMap tiles, custom divIcon (no images), click-to-place marker, show lat/lng display, lazy-loaded with `React.lazy()`
4. **Ongole presets**: Quick-select buttons for demo (Ongole, Guntur, Vijayawada, etc. from existing DEMO_LOCATIONS in utils.js)

**Validation:** Reject lat outside 5-40 or lon outside 65-100 with message "Location must be within India"

**Props:** `onSelect(lat, lng)`, `initialLat`, `initialLng`, `onCancel()`

### Donor Onboarding Checklist ❌ NEEDS IMPLEMENTATION
File: Update `src/pages/donor/Dashboard.jsx`

**For new donors (check `profile.eligibilityIssues.length > 0`):**
- Display a prominent card/banner with checklist items
- Map each eligibilityIssues string to an action button:
  - "Location sharing required" → Open LocationPicker modal, call `donor.updateLocation()`
  - "Availability is turned off" → Show inline toggle for `donor.updateAvailability(true)`
  - "Health declaration needed" → Show checkbox + submit for `donor.updateHealthDeclaration(true)`
  - "Next eligible on YYYY-MM-DD" → Show date picker for `donor.updateLastDonation(date)`
- After any fix: refetch `donor.getProfile()` AND `requests.nearby()` immediately
- Show progress: "3 of 4 steps complete"

### Admin Console Page ✅ DONE (placeholder)
File: `src/pages/AdminConsole.jsx` - Simple "Coming soon" screen

---

## STAGE 2: Real-Time (NOT STARTED)

### Install WebSocket
```bash
npm install @stomp/stompjs
```

### Realtime Provider ❌ NEEDS IMPLEMENTATION
File: `src/lib/realtime.js`

**Setup:**
- Connect to `VITE_WS_URL` or `ws(s)://<window.location.host>/ws` by default
- `connectHeaders: { Authorization: 'Bearer ' + getAccessToken() }`
- Use `beforeConnect` callback to refresh token before each reconnect
- Subscribe to `/user/queue/alerts`
- `reconnectDelay: 3000`, `heartbeatIncoming: 10000`, `heartbeatOutgoing: 10000`

**Event types:**
- `NEW_ALERT`: Add to nearby list, open modal for most urgent, vibrate + notification if tab hidden
- `DONOR_ACCEPTED`, `DONOR_DECLINED`, `WAVE_EXPANDED`: Refetch dashboard/tracker, show toast
- `REQUEST_FILLED`, `REQUEST_CANCELLED`: Update card state, close modal, show calm message

File: `src/context/RealtimeContext.jsx` - Provider wrapping authenticated layout

### vite.config.js Proxy ❌ NEEDS IMPLEMENTATION
Add:
```javascript
server: {
  proxy: {
    '/ws': {
      target: 'http://localhost:8080',
      ws: true
    }
  }
}
```

### Donor: Real-Time Alerts ❌ NEEDS IMPLEMENTATION
Update: `src/pages/donor/NearbyRequests.jsx`

- On `NEW_ALERT` event: insert into list, open full-screen modal, call `navigator.vibrate([200, 100, 200])`, show `Notification` if tab hidden (request permission with button)
- On `REQUEST_FILLED` or `REQUEST_CANCELLED`: show calm "filled/cancelled, thank you" overlay, close modal
- Increase bell icon count (integrate notification count API)

### Hospital: Real-Time Tracker ❌ NEEDS IMPLEMENTATION
File: `src/pages/hospital/RequestTracker.jsx` - NEW FILE

Route: `/hospital/requests/:id`

**Layout:**
- Circular progress ring: `unitsAccepted / unitsNeeded`
- Current search radius: "Searching within 12 km"
- Donor list:
  - ACCEPTED donors: show name + `<a href="tel:{phone}">Call</a>`
  - Others: "Donor 1", "Donor 2" labels
- Cancel button with confirmation modal
- Celebration animation when status=FILLED (confetti + large success message)

**Real-time:** On `DONOR_ACCEPTED`, `DONOR_DECLINED`, `WAVE_EXPANDED`, `REQUEST_FILLED`: refetch `requests.getTracker(id)`, show toast

### Polling Fallback ❌ NEEDS IMPLEMENTATION
- Poll every 5s when WebSocket disconnected, 30s when connected
- Show connection chip: "Live" (green pulsing dot) or "Reconnecting, refreshing every 5s" (amber dot)

---

## STAGE 3: Production Polish (NOT STARTED)

### vercel.json ❌ NEEDS FILE
```json
{
  "rewrites": [{ "source": "/(.*)", "destination": "/index.html" }]
}
```

### Static Pages ❌ NEED FILES
- `src/pages/Privacy.jsx`: Privacy policy boilerplate
- `src/pages/Terms.jsx`: Terms of service boilerplate
- Footer component in `src/components/Footer.jsx`: Disclaimer "GoldenHour connects people and does not replace medical screening. Demo data is synthetic."

### 404 Page ❌ NEEDS FILE
File: `src/pages/NotFound.jsx` - Golden Hour styled 404

### Error Boundary ❌ NEEDS IMPLEMENTATION
File: `src/components/ErrorBoundary.jsx`

Wrap `<App>` in `main.jsx`, catch React errors, show friendly recovery screen

### Page Titles ❌ NEEDS IMPLEMENTATION
Add `<title>` tags to all pages using `react-helmet-async` or manual `document.title`

### Favicon ❌ NEEDS FILE
Replace `public/favicon.svg` with blood drop + heart logo

### No Console Logging ❌ NEEDS CLEANUP
Remove all `console.log`, `console.error` from production build (vite build strips them automatically)

### Responsive Testing ❌ NEEDS VERIFICATION
Test at 360px, 768px, 1280px viewports, ensure 48px touch targets

### Keyboard Accessibility ❌ NEEDS AUDIT
- Tab order logical
- Focus visible on all interactive elements
- Escape closes modals
- Enter submits forms

---

## API Mapping Notes

**Already handled in api.js:**
- Role mapping: UI uses "HOSPITAL" internally, but backend expects "REQUESTER" ✅
- Urgency mapping: UI uses "PLANNED", backend uses "ROUTINE" - NEEDS UPDATE in CreateRequest.jsx
- BloodGroup: UI displays "O+", backend uses "O_POSITIVE" - NEEDS helper in utils.js
- Time parsing: IST without offset, needs +05:30 appended - NEEDS helper in utils.js

**Time Helper Needed:**
```javascript
// Add to src/lib/utils.js
export const parseISTTime = (isoStr) => {
  if (!isoStr) return null;
  const clean = isoStr.split('.')[0]; // Drop fractional seconds
  return new Date(clean + '+05:30');
};

export const formatISTTime = (date) => {
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    dateStyle: 'medium',
    timeStyle: 'short'
  }).format(date);
};
```

---

## Files That Need Updates

1. `src/App.jsx` - Add /register, /admin, /privacy, /terms, /hospital/requests/:id routes
2. `src/context/AuthContext.jsx` - Map "HOSPITAL" → "REQUESTER" on registration
3. `src/lib/utils.js` - Add parseISTTime, formatISTTime, urgency mapping (PLANNED→ROUTINE)
4. `src/pages/donor/Dashboard.jsx` - Add onboarding checklist
5. `src/pages/hospital/CreateRequest.jsx` - Map PLANNED→ROUTINE before API call
6. `src/components/Layout.jsx` - Add bell icon with unread count
7. All date displays - Use parseISTTime + formatISTTime

---

## Commands to Run After Completion

```powershell
# Install WebSocket library
cd C:\projects\lifelink\frontend
npm install @stomp/stompjs react-helmet-async

# Build and verify
npm run build > build.log 2>&1
Get-Content build.log -Tail 20

# Commit each stage
git add -A
git commit -m "Frontend: Stage 1 realistic accounts"
git commit -m "Frontend: Stage 2 real-time"
git commit -m "Frontend: Stage 3 production polish"
```

---

## Current Status
- Login page: ✅ Enhanced with validation, show/hide password, error handling
- .env files: ✅ Created with VITE_SHOW_DEMO_LOGINS flag
- Register page: ❌ Skeleton created, needs full wizard implementation
- LocationPicker: ❌ Skeleton created, needs all 4 methods
- Admin console: ✅ Placeholder route needed in App.jsx
- Real-time: ❌ Not started (Stage 2)
- Production: ❌ Not started (Stage 3)
