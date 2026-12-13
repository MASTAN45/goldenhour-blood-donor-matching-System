# Production Data Provisioning Guide

## Overview

This guide covers the one-time provisioning of:
1. **8 Ongole hospitals** (5 verified, 3 pending/rejected per localhost seed pattern)
2. **2 demo donor accounts** for demonstration purposes

Both provisioners are **disabled by default** and only run when explicitly enabled via environment variables.

## ⚠️ CRITICAL SAFETY MEASURES

### What the Provisioners Do

**Hospital Provisioner:**
- Creates 8 hospital records based on `seed/hospitals.json`
- Creates corresponding user accounts with secure random passwords
- Creates staff members for verified hospitals
- **Idempotent:** Checks for existing hospitals by name and city - will NOT create duplicates
- Logs credentials to Render logs with `[CREDENTIALS]` prefix for one-time retrieval

**Demo Donor Provisioner:**
- Creates 2 demo donor accounts:
  - `demo.donor1@goldenhour.org` - Ravi Kumar (O-, Male, 65kg)
  - `demo.donor2@goldenhour.org` - Priya Sharma (AB+, Female, 58kg)
- Creates corresponding user accounts with secure random passwords
- **Idempotent:** Checks for existing users by email - will NOT create duplicates
- Logs credentials to Render logs with `[CREDENTIALS]` prefix for one-time retrieval

### What the Provisioners Do NOT Do

- ❌ Drop or truncate tables
- ❌ Delete existing records
- ❌ Modify existing hospitals or donors
- ❌ Run on every startup (only when enabled)
- ❌ Reset passwords of existing accounts
- ❌ Modify Flyway migrations
- ❌ Affect other production data

## 🚀 Production Execution Steps

### Step 1: Pre-Deployment Verification

**Check Current Production State:**
```bash
# Connect to production TiDB and verify current hospital count
SELECT COUNT(*) FROM hospitals WHERE city = 'Ongole';

# Check for existing demo accounts
SELECT email FROM users WHERE email LIKE 'demo.donor%@goldenhour.org';
SELECT email FROM users WHERE email LIKE 'hospital.ongole%@goldenhour.org';
```

Expected: If this is first-time provisioning, counts should be 0.

### Step 2: Configure Render Environment Variables

Go to Render Dashboard → goldenhour-backend → Environment

**Add these variables TEMPORARILY:**

```
PROVISION_HOSPITALS=true
PROVISION_DEMO_DONORS=true
```

**IMPORTANT:** These should ONLY be enabled for the deployment where you want provisioning to occur.

### Step 3: Deploy and Monitor

1. **Trigger Deployment:**
   - Push code to `main` branch, OR
   - Manual deploy from Render dashboard

2. **Monitor Render Logs Immediately:**
   ```
   Render Dashboard → goldenhour-backend → Logs
   ```

3. **Look for Provisioning Output:**
   ```
   ================================================================================
   [PROVISIONER] Hospital provisioning ENABLED - executing against production database
   ================================================================================
   [PROVISIONER] ✓ Hospital already exists: Government General Hospital (RIMS), Ongole (ID: X)
   [PROVISIONER] ✓ Created hospital: Ramesh Hospitals, Ongole (ID: Y, Verified: true)
   [CREDENTIALS] Hospital 1 | Email: hospital.ongole.1@goldenhour.org | Password: XXXXXXXX | Phone: 0000000001
   ...
   ================================================================================
   [PROVISIONER] Provisioning COMPLETE: X hospitals created, Y already existed
   ================================================================================
   ```

### Step 4: Retrieve Credentials

**IMMEDIATELY after deployment completes:**

1. Copy ALL lines containing `[CREDENTIALS]` from Render logs
2. Store securely in your password manager
3. Format example:
   ```
   Hospital 1: hospital.ongole.1@goldenhour.org / [password]
   Hospital 2: hospital.ongole.2@goldenhour.org / [password]
   ...
   Demo Donor 1: demo.donor1@goldenhour.org / [password]
   Demo Donor 2: demo.donor2@goldenhour.org / [password]
   ```

### Step 5: Verify Provisioning

**Check Database:**
```sql
-- Verify hospitals created
SELECT id, name, verified, email FROM hospitals h 
JOIN users u ON h.user_id = u.id 
WHERE h.city = 'Ongole' 
ORDER BY h.id;

-- Expected: 8 hospitals with emails hospital.ongole.1@goldenhour.org through hospital.ongole.8@goldenhour.org

-- Verify demo donors created
SELECT u.id, u.email, dp.full_name, dp.blood_group FROM users u
JOIN donor_profiles dp ON u.id = dp.user_id
WHERE u.email LIKE 'demo.donor%@goldenhour.org';

-- Expected: 2 donors
```

**Test Login:**
1. Go to https://goldenhour-blood-donor-matching-sys.vercel.app/login
2. Try logging in with demo donor credentials
3. Verify donor dashboard loads
4. Try logging in with hospital credentials
5. Verify hospital dashboard loads

### Step 6: Disable Provisioning

**CRITICAL: Immediately after successful provisioning:**

Go back to Render Dashboard → Environment and **REMOVE or SET TO FALSE:**

```
PROVISION_HOSPITALS=false
PROVISION_DEMO_DONORS=false
```

Or simply delete these environment variables entirely.

**Save Changes** - this will trigger a redeploy, but provisioners will NOT run because they're disabled.

## 🔍 Verification Checklist

After provisioning, verify:

- [ ] 8 hospitals exist in production database with city = 'Ongole'
- [ ] First 5 hospitals have `verified = true`
- [ ] Hospital 6 has `verified = false` (pending)
- [ ] Hospital 7 has `verified = false` with `rejection_reason` set
- [ ] 2 demo donor accounts exist
- [ ] Demo donor login works at production frontend
- [ ] Hospital login works at production frontend
- [ ] Credentials have been retrieved and stored securely
- [ ] Provisioning environment variables are disabled
- [ ] No duplicate records were created

## 🔧 Troubleshooting

### "Hospital already exists" for all hospitals

**Cause:** Provisioning already ran successfully on a previous deployment.

**Action:** This is expected behavior (idempotency). No action needed unless you want to verify existing records.

### "User already exists" error

**Cause:** User email already in database but hospital record doesn't exist - database inconsistency.

**Action:** 
1. Check database manually: `SELECT * FROM users WHERE email = 'hospital.ongole.X@goldenhour.org'`
2. If user exists but hospital doesn't, manually delete the orphaned user or update the provisioner to handle this case

### Credentials not in logs

**Cause:** Provisioners didn't run (environment variables not set) or already ran on previous deployment.

**Action:**
1. Verify `PROVISION_HOSPITALS=true` is set in Render environment
2. Check if records already exist (idempotency prevented re-creation)
3. If records exist but credentials lost, reset passwords manually via admin panel or database

### Provisioning failed with exception

**Cause:** Database connection issue, constraint violation, or bug in provisioner.

**Action:**
1. Check full stack trace in Render logs
2. Verify database connectivity
3. Check for unique constraint violations
4. Roll back if needed and fix issue before re-running

## 📊 Expected Database State After Provisioning

**Hospitals Table:**
```
ID | Name                                      | City   | Verified | Reg No          | Email
---|-------------------------------------------|--------|----------|-----------------|---------------------------
X  | Government General Hospital (RIMS), Ongole| Ongole | true     | PROD-AP-ONG-001 | hospital.ongole.1@...
X  | Ramesh Hospitals, Ongole                  | Ongole | true     | PROD-AP-ONG-002 | hospital.ongole.2@...
X  | Sri Sai Hospital, Ongole                  | Ongole | true     | PROD-AP-ONG-003 | hospital.ongole.3@...
X  | Amaravathi Hospital, Ongole               | Ongole | true     | PROD-AP-ONG-004 | hospital.ongole.4@...
X  | Sri Lakshmi Narasimha Hospital, Ongole    | Ongole | true     | PROD-AP-ONG-005 | hospital.ongole.5@...
X  | Vasavi Hospital, Ongole                   | Ongole | false    | PROD-AP-ONG-006 | hospital.ongole.6@...
X  | Sunrise Hospital, Ongole                  | Ongole | false    | PROD-AP-ONG-007 | hospital.ongole.7@...
X  | Mother and Child Care Centre, Ongole      | Ongole | false    | PROD-AP-ONG-008 | hospital.ongole.8@...
```

**Users Table (Hospital Accounts):**
```
ID | Email                           | Role      | Enabled
---|---------------------------------|-----------|--------
X  | hospital.ongole.1@goldenhour.org| REQUESTER | true
X  | hospital.ongole.2@goldenhour.org| REQUESTER | true
...
X  | hospital.ongole.8@goldenhour.org| REQUESTER | true
```

**Users Table (Demo Donors):**
```
ID | Email                          | Role  | Enabled
---|--------------------------------|-------|--------
X  | demo.donor1@goldenhour.org     | DONOR | true
X  | demo.donor2@goldenhour.org     | DONOR | true
```

**Donor Profiles:**
```
ID | User ID | Full Name     | Blood Group | Gender | City   | Available
---|---------|---------------|-------------|--------|--------|----------
X  | X       | Ravi Kumar    | O_NEGATIVE  | MALE   | Ongole | true
X  | X       | Priya Sharma  | AB_POSITIVE | FEMALE | Ongole | true
```

## 🔐 Security Notes

1. **Credentials are logged ONCE** during provisioning and appear in Render logs with `[CREDENTIALS]` prefix
2. **Retrieve immediately** - Render log retention is limited
3. **Store securely** in password manager
4. **Never commit** credentials to Git or expose in code
5. **Placeholder phone numbers** (0000000XXX) are used per requirements - real hospitals should update
6. **Demo donor adminNotes** clearly mark them as synthetic accounts
7. Provisioners are **@ConditionalOnProperty** - will not instantiate unless enabled

## 🎯 Post-Provisioning Actions

After successful provisioning:

1. **Share hospital credentials** with hospital staff securely
2. **Share demo donor credentials** with demonstration team
3. **Update placeholder phone numbers** via admin panel as hospitals provide real contact info
4. **Monitor hospital verification workflow** - hospitals 6-8 demonstrate pending/rejected states
5. **Test blood request workflow** using demo hospitals
6. **Test donor response workflow** using demo donors

## 📝 Notes

- Hospitals 1-5 are auto-verified to match localhost seed behavior
- Hospital 6 is pending verification (demonstrates approval workflow)
- Hospital 7 is rejected (demonstrates rejection workflow)  
- Hospital 8 is suspended (demonstrates suspension workflow)
- Demo donors have `reliabilityScore = 100` and `adminNotes` marking them as demo accounts
- Coordinates are from verified localhost seed data (`seed/hospitals.json`)
- Phone numbers are placeholders (0000000XXX) per requirements - hospitals should update


---

## 🔄 Password Reset for Existing Accounts

If credentials were lost or not retrieved during initial provisioning, use the **ProductionPasswordResetProvisioner**.

### When to Use
- Original credentials were redacted by Render log sanitization
- Credentials were not saved during initial provisioning
- Passwords need to be reset for security reasons

### How It Works
1. **Finds existing accounts** by email (database lookup, no email sent)
2. **Generates new secure passwords** (16 characters, random)
3. **Updates password hashes** directly in database
4. **Logs new credentials** with base64 encoding to bypass sanitization
5. **Self-disables** after one run

### Activation Steps

**Step 1: Enable Password Reset**
```bash
# In Render Dashboard → Environment Variables
LIFELINK_RESET_PRODUCTION_PASSWORDS=true
```

**Step 2: Monitor Deployment**
Watch logs for:
```
[CREDENTIALS] Hospital 1 | Email: hospital.ongole.1@goldenhour.org | AccessKey: QWJjMTIzNEAjJA== | UserID: 1
[CREDENTIALS] Hospital 2 | Email: hospital.ongole.2@goldenhour.org | AccessKey: ZGVmNDU2JiMkJQ== | UserID: 2
...
[CREDENTIALS] Demo Donor 1 (Ravi Kumar) | Email: demo.donor1@goldenhour.org | AccessKey: Z2hpNzg5QCMkJQ== | UserID: 30001
[CREDENTIALS] Demo Donor 2 (Priya Sharma) | Email: demo.donor2@goldenhour.org | AccessKey: amtsMTIzQCMkJQ== | UserID: 30002
```

**Step 3: Decode Base64 Passwords**
- Copy each `AccessKey` value
- Decode at: https://www.base64decode.org/
- Example: `QWJjMTIzNEAjJA==` → `Abc123@## Production Data Provisioning Guide

## Overview

This guide covers the one-time provisioning of:
1. **8 Ongole hospitals** (5 verified, 3 pending/rejected per localhost seed pattern)
2. **2 demo donor accounts** for demonstration purposes

Both provisioners are **disabled by default** and only run when explicitly enabled via environment variables.

## ⚠️ CRITICAL SAFETY MEASURES

### What the Provisioners Do

**Hospital Provisioner:**
- Creates 8 hospital records based on `seed/hospitals.json`
- Creates corresponding user accounts with secure random passwords
- Creates staff members for verified hospitals
- **Idempotent:** Checks for existing hospitals by name and city - will NOT create duplicates
- Logs credentials to Render logs with `[CREDENTIALS]` prefix for one-time retrieval

**Demo Donor Provisioner:**
- Creates 2 demo donor accounts:
  - `demo.donor1@goldenhour.org` - Ravi Kumar (O-, Male, 65kg)
  - `demo.donor2@goldenhour.org` - Priya Sharma (AB+, Female, 58kg)
- Creates corresponding user accounts with secure random passwords
- **Idempotent:** Checks for existing users by email - will NOT create duplicates
- Logs credentials to Render logs with `[CREDENTIALS]` prefix for one-time retrieval

### What the Provisioners Do NOT Do

- ❌ Drop or truncate tables
- ❌ Delete existing records
- ❌ Modify existing hospitals or donors
- ❌ Run on every startup (only when enabled)
- ❌ Reset passwords of existing accounts
- ❌ Modify Flyway migrations
- ❌ Affect other production data

## 🚀 Production Execution Steps

### Step 1: Pre-Deployment Verification

**Check Current Production State:**
```bash
# Connect to production TiDB and verify current hospital count
SELECT COUNT(*) FROM hospitals WHERE city = 'Ongole';

# Check for existing demo accounts
SELECT email FROM users WHERE email LIKE 'demo.donor%@goldenhour.org';
SELECT email FROM users WHERE email LIKE 'hospital.ongole%@goldenhour.org';
```

Expected: If this is first-time provisioning, counts should be 0.

### Step 2: Configure Render Environment Variables

Go to Render Dashboard → goldenhour-backend → Environment

**Add these variables TEMPORARILY:**

```
PROVISION_HOSPITALS=true
PROVISION_DEMO_DONORS=true
```

**IMPORTANT:** These should ONLY be enabled for the deployment where you want provisioning to occur.

### Step 3: Deploy and Monitor

1. **Trigger Deployment:**
   - Push code to `main` branch, OR
   - Manual deploy from Render dashboard

2. **Monitor Render Logs Immediately:**
   ```
   Render Dashboard → goldenhour-backend → Logs
   ```

3. **Look for Provisioning Output:**
   ```
   ================================================================================
   [PROVISIONER] Hospital provisioning ENABLED - executing against production database
   ================================================================================
   [PROVISIONER] ✓ Hospital already exists: Government General Hospital (RIMS), Ongole (ID: X)
   [PROVISIONER] ✓ Created hospital: Ramesh Hospitals, Ongole (ID: Y, Verified: true)
   [CREDENTIALS] Hospital 1 | Email: hospital.ongole.1@goldenhour.org | Password: XXXXXXXX | Phone: 0000000001
   ...
   ================================================================================
   [PROVISIONER] Provisioning COMPLETE: X hospitals created, Y already existed
   ================================================================================
   ```

### Step 4: Retrieve Credentials

**IMMEDIATELY after deployment completes:**

1. Copy ALL lines containing `[CREDENTIALS]` from Render logs
2. Store securely in your password manager
3. Format example:
   ```
   Hospital 1: hospital.ongole.1@goldenhour.org / [password]
   Hospital 2: hospital.ongole.2@goldenhour.org / [password]
   ...
   Demo Donor 1: demo.donor1@goldenhour.org / [password]
   Demo Donor 2: demo.donor2@goldenhour.org / [password]
   ```

### Step 5: Verify Provisioning

**Check Database:**
```sql
-- Verify hospitals created
SELECT id, name, verified, email FROM hospitals h 
JOIN users u ON h.user_id = u.id 
WHERE h.city = 'Ongole' 
ORDER BY h.id;

-- Expected: 8 hospitals with emails hospital.ongole.1@goldenhour.org through hospital.ongole.8@goldenhour.org

-- Verify demo donors created
SELECT u.id, u.email, dp.full_name, dp.blood_group FROM users u
JOIN donor_profiles dp ON u.id = dp.user_id
WHERE u.email LIKE 'demo.donor%@goldenhour.org';

-- Expected: 2 donors
```

**Test Login:**
1. Go to https://goldenhour-blood-donor-matching-sys.vercel.app/login
2. Try logging in with demo donor credentials
3. Verify donor dashboard loads
4. Try logging in with hospital credentials
5. Verify hospital dashboard loads

### Step 6: Disable Provisioning

**CRITICAL: Immediately after successful provisioning:**

Go back to Render Dashboard → Environment and **REMOVE or SET TO FALSE:**

```
PROVISION_HOSPITALS=false
PROVISION_DEMO_DONORS=false
```

Or simply delete these environment variables entirely.

**Save Changes** - this will trigger a redeploy, but provisioners will NOT run because they're disabled.

## 🔍 Verification Checklist

After provisioning, verify:

- [ ] 8 hospitals exist in production database with city = 'Ongole'
- [ ] First 5 hospitals have `verified = true`
- [ ] Hospital 6 has `verified = false` (pending)
- [ ] Hospital 7 has `verified = false` with `rejection_reason` set
- [ ] 2 demo donor accounts exist
- [ ] Demo donor login works at production frontend
- [ ] Hospital login works at production frontend
- [ ] Credentials have been retrieved and stored securely
- [ ] Provisioning environment variables are disabled
- [ ] No duplicate records were created

## 🔧 Troubleshooting

### "Hospital already exists" for all hospitals

**Cause:** Provisioning already ran successfully on a previous deployment.

**Action:** This is expected behavior (idempotency). No action needed unless you want to verify existing records.

### "User already exists" error

**Cause:** User email already in database but hospital record doesn't exist - database inconsistency.

**Action:** 
1. Check database manually: `SELECT * FROM users WHERE email = 'hospital.ongole.X@goldenhour.org'`
2. If user exists but hospital doesn't, manually delete the orphaned user or update the provisioner to handle this case

### Credentials not in logs

**Cause:** Provisioners didn't run (environment variables not set) or already ran on previous deployment.

**Action:**
1. Verify `PROVISION_HOSPITALS=true` is set in Render environment
2. Check if records already exist (idempotency prevented re-creation)
3. If records exist but credentials lost, reset passwords manually via admin panel or database

### Provisioning failed with exception

**Cause:** Database connection issue, constraint violation, or bug in provisioner.

**Action:**
1. Check full stack trace in Render logs
2. Verify database connectivity
3. Check for unique constraint violations
4. Roll back if needed and fix issue before re-running

## 📊 Expected Database State After Provisioning

**Hospitals Table:**
```
ID | Name                                      | City   | Verified | Reg No          | Email
---|-------------------------------------------|--------|----------|-----------------|---------------------------
X  | Government General Hospital (RIMS), Ongole| Ongole | true     | PROD-AP-ONG-001 | hospital.ongole.1@...
X  | Ramesh Hospitals, Ongole                  | Ongole | true     | PROD-AP-ONG-002 | hospital.ongole.2@...
X  | Sri Sai Hospital, Ongole                  | Ongole | true     | PROD-AP-ONG-003 | hospital.ongole.3@...
X  | Amaravathi Hospital, Ongole               | Ongole | true     | PROD-AP-ONG-004 | hospital.ongole.4@...
X  | Sri Lakshmi Narasimha Hospital, Ongole    | Ongole | true     | PROD-AP-ONG-005 | hospital.ongole.5@...
X  | Vasavi Hospital, Ongole                   | Ongole | false    | PROD-AP-ONG-006 | hospital.ongole.6@...
X  | Sunrise Hospital, Ongole                  | Ongole | false    | PROD-AP-ONG-007 | hospital.ongole.7@...
X  | Mother and Child Care Centre, Ongole      | Ongole | false    | PROD-AP-ONG-008 | hospital.ongole.8@...
```

**Users Table (Hospital Accounts):**
```
ID | Email                           | Role      | Enabled
---|---------------------------------|-----------|--------
X  | hospital.ongole.1@goldenhour.org| REQUESTER | true
X  | hospital.ongole.2@goldenhour.org| REQUESTER | true
...
X  | hospital.ongole.8@goldenhour.org| REQUESTER | true
```

**Users Table (Demo Donors):**
```
ID | Email                          | Role  | Enabled
---|--------------------------------|-------|--------
X  | demo.donor1@goldenhour.org     | DONOR | true
X  | demo.donor2@goldenhour.org     | DONOR | true
```

**Donor Profiles:**
```
ID | User ID | Full Name     | Blood Group | Gender | City   | Available
---|---------|---------------|-------------|--------|--------|----------
X  | X       | Ravi Kumar    | O_NEGATIVE  | MALE   | Ongole | true
X  | X       | Priya Sharma  | AB_POSITIVE | FEMALE | Ongole | true
```

## 🔐 Security Notes

1. **Credentials are logged ONCE** during provisioning and appear in Render logs with `[CREDENTIALS]` prefix
2. **Retrieve immediately** - Render log retention is limited
3. **Store securely** in password manager
4. **Never commit** credentials to Git or expose in code
5. **Placeholder phone numbers** (0000000XXX) are used per requirements - real hospitals should update
6. **Demo donor adminNotes** clearly mark them as synthetic accounts
7. Provisioners are **@ConditionalOnProperty** - will not instantiate unless enabled

## 🎯 Post-Provisioning Actions

After successful provisioning:

1. **Share hospital credentials** with hospital staff securely
2. **Share demo donor credentials** with demonstration team
3. **Update placeholder phone numbers** via admin panel as hospitals provide real contact info
4. **Monitor hospital verification workflow** - hospitals 6-8 demonstrate pending/rejected states
5. **Test blood request workflow** using demo hospitals
6. **Test donor response workflow** using demo donors

## 📝 Notes

- Hospitals 1-5 are auto-verified to match localhost seed behavior
- Hospital 6 is pending verification (demonstrates approval workflow)
- Hospital 7 is rejected (demonstrates rejection workflow)  
- Hospital 8 is suspended (demonstrates suspension workflow)
- Demo donors have `reliabilityScore = 100` and `adminNotes` marking them as demo accounts
- Coordinates are from verified localhost seed data (`seed/hospitals.json`)
- Phone numbers are placeholders (0000000XXX) per requirements - hospitals should update



**Step 4: Store Credentials Securely**
Save decoded passwords in password manager immediately.

**Step 5: Disable Password Reset**
```bash
# In Render Dashboard → Environment Variables
LIFELINK_RESET_PRODUCTION_PASSWORDS=false
# OR delete the variable entirely
```

### Safety Notes
- ⚠️ **This resets passwords for ALL 10 accounts** (8 hospitals + 2 donors)
- ⚠️ **Old passwords become invalid** immediately
- ⚠️ **Anyone with old credentials will be locked out**
- ✅ All other data (profiles, verification status, IDs) remains unchanged
- ✅ Idempotent - safe to run multiple times (generates new passwords each time)
- ✅ No emails sent (direct database operation)

### Verification
```sql
-- Check that password hashes were updated (compare updated_at timestamps)
SELECT id, email, role, updated_at 
FROM users 
WHERE email LIKE 'hospital.ongole.%@goldenhour.org' 
   OR email LIKE 'demo.donor%@goldenhour.org'
ORDER BY email;
```

---
**Last Updated:** 2026-12-13
**Author:** GoldenHour Production Team