# Backup & Restore Runbook — GoldenHour

## 1. Recovery Objectives
- **RPO (Recovery Point Objective)**:
  - **24 hours** via scheduled nightly logical backups (`scripts/backup.ps1` or managed MySQL daily snapshots).
  - *Recommended production upgrade*: Enable automated point-in-time binary logs (PITR) on managed MySQL (RDS/PlanetScale/Aiven/DO) to narrow RPO to ~5 minutes.
- **RTO (Recovery Time Objective)**:
  - **Target**: <= 15 minutes end-to-end (including instance restore + health verification).
  - **Measured Local MySQL 8.4 Baseline (2026-11-28)**:
    - Backup dump (`lifelink`, 23 tables, compressed `.sql.gz` + `.sha256`): **1.98 s** (`20.19 KB`).
    - Checksum verification + empty-schema recreate + row-count parity check across all **23** tables: **4.38 s**.

## 2. Backup Script (`scripts/backup.ps1`)
Creates an atomic (`--single-transaction`) MySQL dump including routines, triggers, events, and binary hex-blobs, compresses it to `backups/goldenhour-<db>-YYYYMMDD-HHmmss.sql.gz` (git-ignored), generates a `.sha256` sidecar, and prunes backups older than `-RetainDays` (default 30).
Credentials are passed via `$env:MYSQL_PWD` (never on CLI arguments) and cleaned in `finally`.

### Production Usage
```powershell
$env:DB_HOST = "prod-db.internal"
$env:DB_PORT = "3306"
$env:DB_NAME = "goldenhour"
$env:DB_USERNAME = "goldenhour_backup"
$env:DB_PASSWORD = "<strong-secret>"
$env:DB_BACKUP_SSL_MODE = "VERIFY_IDENTITY"
.\scripts\backup.ps1 -RetainDays 30
```

### Daily Scheduler Setup (Windows Server / Ops Host)
Schedule daily at **03:00 IST** (after the 02:30 IST `DataRetentionCleanupJob`):
```powershell
schtasks /Create /SC DAILY /ST 03:00 /TN "GoldenHour-Nightly-Backup" `
  /TR "powershell.exe -NoProfile -ExecutionPolicy Bypass -File C:\ops\scripts\backup.ps1 -RetainDays 30"
```
**Off-host copy**: Upload each `.sql.gz` and `.sha256` artifact to private encrypted object storage (S3/R2/GCS with server-side KMS encryption and versioning/object-lock enabled; never store backups only on the database host).

## 3. Tested Restore Drill (`scripts/restore-test.ps1`)
Verifies that backups actually restore cleanly—not merely that files exist:
1. Locates the newest `backups/goldenhour-*.sql.gz` (or `-BackupFile`).
2. Recomputes SHA-256 and aborts immediately on checksum mismatch.
3. Decompresses into a temporary `.sql` file and creates isolated `lifelink_restore_check` (or clean-wipes `-FallbackDatabase lifelink_test` when running under a non-DBA dev account lacking `CREATE DATABASE`).
4. Restores schema + data + routines + triggers via `mysql.exe`.
5. Compares table list AND exact `COUNT(*)` across **every** table against `$SourceDatabase`, logging elapsed RTO, then drops temporary restore artifacts in `finally`.

### Latest Verified Drill Output (2026-11-28, MySQL 8.4)
```text
[BACKUP] Dumping database 'lifelink' from 127.0.0.1:3306...
[BACKUP] OK: backups\goldenhour-lifelink-20261128-012852.sql.gz (20.19 KB) SHA256=e6ee938f47f24d9e6ff2c26ee853e4fb1f5865bbc2b814f053ff9621fc2b472e duration=1.98s
[RESTORE-DRILL] Checksum verified: e6ee938f47f24d9e6ff2c26ee853e4fb1f5865bbc2b814f053ff9621fc2b472e
[RESTORE-DRILL] Notice: CREATE DATABASE denied for user 'lifelink'; wiping & restoring into scratch DB 'lifelink_test'...
[RESTORE-DRILL] PASS: Restored 23 tables into 'lifelink_test' with 100% row-count parity in 4.38s.
```

## 4. Monthly Restore Drill SOP
1. On the 1st Tuesday of each month, run `.\scripts\restore-test.ps1` against the latest offsite production snapshot in an isolated staging/restore instance.
2. Confirm row-count parity + boot backend smoke check against the restored DB (pointing only at the restored schema).
3. Record date, operator, snapshot filename/SHA-256, and measured RTO in the operations log.
