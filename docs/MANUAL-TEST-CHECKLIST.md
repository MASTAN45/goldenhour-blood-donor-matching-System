# Manual Testing Checklist - GoldenHour Platform

**Branch:** feature/realism

---

## Prerequisites
- Backend running on http://localhost:8080
- Frontend running on http://localhost:5173
- MySQL database: lifelink
- Email configured: Brevo API

---

## 1. DONOR REGISTRATION FLOW (PROMPT 3.2 Part A - Fixed)

### Step 1-2: Basic Info
1. Navigate to http://localhost:5173/register
2. Fill email, phone, password (test validation)
3. Fill name, DOB, gender, weight, blood group

### Step 3: Health Declaration (THE FIX)
**Test the race condition fix:**
- Try rapid clicking between Yes/No on health declaration
- Both selections should work without flicker
- Last click should be the final value (no race)
- "Never donated" checkbox should also work correctly

### Step 4: Location & Submit
- Skip or provide location
- Complete registration
- Check for verification email

---

## 2. DONOR PROFILE PAGE (PROMPT 3.2 Parts B & C)

### New Backend Endpoints (Part B):
- GET /api/v1/donors/me/settings - comprehensive profile
- PUT /api/v1/donors/me/settings - update profile  
- GET /api/v1/donors/me/donations - donation history
- POST /api/v1/donors/me/password/change - change password
- GET /api/v1/donors/me/export - export data
- DELETE /api/v1/donors/me - delete account

### Test Each Section:

**Personal Section:**
- View and edit: name, DOB, weight, emergency contact
- Validation: name 2-60 chars, weight 30-200kg, age 18-65
- Phone uniqueness check

**Medical Section:**
- Blood group shows "locked" if donations exist
- Last donation date validation (no future, no before age 18)
- Cooldown calculation: Male 90 days, Female 120 days
- Eligibility status display

**Location Section:**
- Map with current location
- Update location + radius (5-50km)

**Preferences Section:**
- Alerts toggle
- Quiet hours, email alerts (fields exist)

**History Section (NEW):**
- Shows confirmed donations
- Each: date, hospital, city, units donated
- Empty state if no donations

**Account Section (NEW):**
- Change Password: requires current password, validates new
- Export Data: downloads JSON with profile + donations + responses
- Delete Account: requires password confirmation, anonymizes data

---

## 3. END-TO-END FLOW

### Complete Donation Cycle:
1. Hospital creates urgent request (O+ blood, 2 units)
2. **EMAIL TEST:** Donor receives alert email within 2 min
3. Donor clicks email link or visits "Nearby Requests"
4. Donor accepts request
5. Donor receives "accepted" email with next steps
6. Hospital confirms donation (1 unit)
7. **CHECK:** Donation appears in donor's History section
8. Donor receives "thank you" email
9. **CHECK:** Donor's cooldown updates (next eligible date)

---

## 4. VALIDATION TESTING

### Live Validation:
- Email: typo detection (gmial→gmail), format check
- Phone: 10 digits, starts 6-9, duplicate check
- Password: 8 rules checklist, strength meter
- Names: no numbers, 2-60 chars
- Dates: age limits, no future dates
- Weight: 30-200kg range

### Server Responses:
- 400 Bad Request → shows field errors
- 409 Conflict → shows duplicate errors
- All errors clear when fixed

---

## 5. REGRESSION CHECKS

- Hospital registration wizard (4 steps) still works
- Login/logout/forgot password work
- Dashboard shows correct status
- All navigation links functional
- Profile checklist displays

---

## 6. CRITICAL BUGS TO WATCH

### Part A Fix Verification:
- ❌ OLD BUG: Step 3 radio rapid clicks caused race condition
- ✅ NEW FIX: Batch state updates prevent race

### Part B Features:
- Profile settings endpoint works
- Donations endpoint returns correct data
- Password change invalidates old password
- Export includes all data
- Delete account anonymizes (not hard delete)

### Part C Integration:
- Frontend profile sections load data
- All update forms work
- History section displays donations
- Account actions function correctly

---

## PASS CRITERIA

All critical flows must work:
✅ Registration completes without errors
✅ Step 3 radio buttons work correctly (no race)
✅ Profile page loads all sections
✅ Profile updates save correctly
✅ Donation history displays
✅ Password change works
✅ Export downloads data
✅ Email alerts deliver
✅ Accept flow creates donation record
✅ Confirmed donation appears in history

---

## TEST RESULTS

**Date:** _____________
**Tester:** _____________

**Overall Status:** [ ] PASS  [ ] FAIL  [ ] NEEDS FIXES

**Issues Found:**
1. _________________________________
2. _________________________________
3. _________________________________

**Notes:**
_________________________________
_________________________________
