# GoldenHour Backup Integrity & Automated Restore Drill Script
# Verifies SHA-256 checksum, decompresses dump, restores into an ephemeral MySQL schema
# (or approved non-root scratch schema fallback), compares table list + exact row counts against SourceDatabase.

param(
    [string]$BackupFile = "",
    [string]$SourceDatabase = $(if ($env:DB_NAME) { $env:DB_NAME } else { "lifelink" }),
    [string]$TargetDatabase = "lifelink_restore_check",
    [string]$FallbackDatabase = "lifelink_test",
    [string]$SslMode = $(if ($env:DB_BACKUP_SSL_MODE) { $env:DB_BACKUP_SSL_MODE } else { "" })
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$backupsDir = Join-Path $repoRoot "backups"

function Find-MySqlCli([string]$OverrideEnv) {
    $envVal = [Environment]::GetEnvironmentVariable($OverrideEnv)
    if ($envVal -and (Test-Path $envVal)) { return $envVal }
    foreach ($ver in @("8.4", "8.0")) {
        $candidate = "C:\Program Files\MySQL\MySQL Server $ver\bin\mysql.exe"
        if (Test-Path $candidate) { return $candidate }
    }
    $cmd = Get-Command "mysql" -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "Could not locate mysql binary."
}

if ([string]::IsNullOrWhiteSpace($BackupFile)) {
    $latest = Get-ChildItem -Path $backupsDir -Filter "goldenhour-*.sql.gz" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $latest) {
        throw "No .sql.gz backups found in $backupsDir. Run scripts\backup.ps1 first."
    }
    $BackupFile = $latest.FullName
}
if (-not (Test-Path $BackupFile)) {
    throw "Backup file not found: $BackupFile"
}

$shaFile = "$BackupFile.sha256"
if (-not (Test-Path $shaFile)) {
    throw "Missing checksum sidecar: $shaFile"
}

$expectedHash = ((Get-Content $shaFile -Raw).Trim().Split()[0]).ToLowerInvariant()
$actualHash = (Get-FileHash -Path $BackupFile -Algorithm SHA256).Hash.ToLowerInvariant()
if ($expectedHash -ne $actualHash) {
    throw "SHA-256 verification FAILED for $BackupFile (expected $expectedHash, got $actualHash)"
}
Write-Host "[RESTORE-DRILL] Checksum verified: $actualHash" -ForegroundColor Cyan

$mysql = Find-MySqlCli "MYSQL_BIN"
$dbHost = if ($env:DB_HOST) { $env:DB_HOST } else { "127.0.0.1" }
$dbPort = if ($env:DB_PORT) { $env:DB_PORT } else { "3306" }
$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "lifelink" }
$dbPass = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "LifeLink@123" }

$baseArgs = @("-h", $dbHost, "-P", $dbPort, "-u", $dbUser, "--default-character-set=utf8mb4")
if (-not [string]::IsNullOrWhiteSpace($SslMode)) {
    $baseArgs += "--ssl-mode=$SslMode"
}

$tempSql = Join-Path ([System.IO.Path]::GetDirectoryName($BackupFile)) ("restore-tmp-" + [Guid]::NewGuid().ToString("N") + ".sql")
$prevPwd = $env:MYSQL_PWD
$startedAt = Get-Date
$createdEphemeralDb = $false
$activeTargetDb = $TargetDatabase

try {
    $env:MYSQL_PWD = $dbPass

    # Decompress .sql.gz
    $inFs = [System.IO.File]::OpenRead($BackupFile)
    try {
        $gz = New-Object System.IO.Compression.GZipStream($inFs, [System.IO.Compression.CompressionMode]::Decompress)
        try {
            $outFs = [System.IO.File]::Create($tempSql)
            try {
                $gz.CopyTo($outFs)
            } finally {
                $outFs.Dispose()
            }
        } finally {
            $gz.Dispose()
        }
    } finally {
        $inFs.Dispose()
    }

    # Attempt isolated schema creation first; fall back to clean-wiped FallbackDatabase if non-DBA lacks CREATE DATABASE
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $createOut = & $mysql @baseArgs -e "CREATE DATABASE IF NOT EXISTS ``$TargetDatabase`` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;" 2>&1
    $createExit = $LASTEXITCODE
    $ErrorActionPreference = $prevEap

    if ($createExit -eq 0) {
        $createdEphemeralDb = $true
        $activeTargetDb = $TargetDatabase
    } elseif (-not [string]::IsNullOrWhiteSpace($FallbackDatabase)) {
        Write-Host "[RESTORE-DRILL] Notice: CREATE DATABASE denied for user '$dbUser'; wiping & restoring into scratch DB '$FallbackDatabase'..." -ForegroundColor Yellow
        $activeTargetDb = $FallbackDatabase
        $existingTables = & $mysql @baseArgs -N -B -e "SELECT table_name FROM information_schema.tables WHERE table_schema='$activeTargetDb' AND table_type='BASE TABLE';"
        if ($LASTEXITCODE -ne 0) { throw "Failed to query tables on $activeTargetDb" }
        if ($existingTables) {
            $dropSql = "SET FOREIGN_KEY_CHECKS=0;"
            foreach ($tbl in ($existingTables -split "`r?`n" | Where-Object { $_ -and $_.Trim() -ne "" })) {
                $dropSql += " DROP TABLE IF EXISTS ``$activeTargetDb``.``$($tbl.Trim())``;"
            }
            $dropSql += " SET FOREIGN_KEY_CHECKS=1;"
            & $mysql @baseArgs -e $dropSql | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "Failed to prepare clean scratch DB '$activeTargetDb'" }
        }
    } else {
        throw "Cannot create target restore database '$TargetDatabase': $createOut"
    }

    Write-Host "[RESTORE-DRILL] Restoring '$BackupFile' into '$activeTargetDb'..." -ForegroundColor Cyan
    $restoreArgs = $baseArgs + @($activeTargetDb)
    Get-Content -Path $tempSql -Raw -Encoding UTF8 | & $mysql @restoreArgs
    if ($LASTEXITCODE -ne 0) {
        throw "mysql restore exited with code $LASTEXITCODE"
    }

    # Verify table schema parity & exact row counts
    $srcTables = (& $mysql @baseArgs -N -B -e "SELECT table_name FROM information_schema.tables WHERE table_schema='$SourceDatabase' AND table_type='BASE TABLE' ORDER BY table_name;") | Where-Object { $_ }
    $dstTables = (& $mysql @baseArgs -N -B -e "SELECT table_name FROM information_schema.tables WHERE table_schema='$activeTargetDb' AND table_type='BASE TABLE' ORDER BY table_name;") | Where-Object { $_ }

    if (($srcTables -join ",") -ne ($dstTables -join ",")) {
        throw "Table set mismatch between '$SourceDatabase' ($($srcTables.Count)) and restored '$activeTargetDb' ($($dstTables.Count))"
    }

    $mismatches = @()
    foreach ($t in $srcTables) {
        $srcCount = [long](& $mysql @baseArgs -N -B -e "SELECT COUNT(*) FROM ``$SourceDatabase``.``$t``;")
        $dstCount = [long](& $mysql @baseArgs -N -B -e "SELECT COUNT(*) FROM ``$activeTargetDb``.``$t``;")
        if ($srcCount -ne $dstCount) {
            $mismatches += "$t (source=$srcCount, restored=$dstCount)"
        }
    }
    if ($mismatches.Count -gt 0) {
        throw "Row count mismatch after restore: $($mismatches -join '; ')"
    }

    $elapsed = [Math]::Round(((Get-Date) - $startedAt).TotalSeconds, 2)
    Write-Host "[RESTORE-DRILL] PASS: Restored $($dstTables.Count) tables into '$activeTargetDb' with 100% row-count parity in ${elapsed}s." -ForegroundColor Green
} finally {
    if ($createdEphemeralDb) {
        & $mysql @baseArgs -e "DROP DATABASE IF EXISTS ``$TargetDatabase``;" 2>&1 | Out-Null
    }
    if (Test-Path $tempSql) { Remove-Item $tempSql -Force -ErrorAction SilentlyContinue }
    $env:MYSQL_PWD = $prevPwd
}
