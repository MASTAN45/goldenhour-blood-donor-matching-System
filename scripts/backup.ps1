# GoldenHour Automated MySQL Backup Script
# Creates a consistent transactional dump (.sql.gz) + .sha256 checksum under backups/ (git-ignored)
# and enforces retention cleanup. Never passes DB password via CLI flags.

param(
    [string]$Database = $(if ($env:DB_NAME) { $env:DB_NAME } else { "lifelink" }),
    [string]$OutputDir = "",
    [int]$RetainDays = 30,
    [string]$SslMode = $(if ($env:DB_BACKUP_SSL_MODE) { $env:DB_BACKUP_SSL_MODE } else { "" })
)

$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($OutputDir)) {
    $OutputDir = Join-Path $repoRoot "backups"
}
if (-not (Test-Path $OutputDir)) {
    New-Item -ItemType Directory -Path $OutputDir -Force | Out-Null
}

function Find-MySqlBinary([string]$Name, [string]$OverrideEnv) {
    $envVal = [Environment]::GetEnvironmentVariable($OverrideEnv)
    if ($envVal -and (Test-Path $envVal)) { return $envVal }
    foreach ($ver in @("8.4", "8.0")) {
        $candidate = "C:\Program Files\MySQL\MySQL Server $ver\bin\$Name.exe"
        if (Test-Path $candidate) { return $candidate }
    }
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "Could not locate $Name binary. Set $OverrideEnv or add MySQL bin to PATH."
}

$mysqldump = Find-MySqlBinary "mysqldump" "MYSQLDUMP_BIN"
$dbHost = if ($env:DB_HOST) { $env:DB_HOST } else { "127.0.0.1" }
$dbPort = if ($env:DB_PORT) { $env:DB_PORT } else { "3306" }
$dbUser = if ($env:DB_USERNAME) { $env:DB_USERNAME } else { "lifelink" }
$dbPass = if ($env:DB_PASSWORD) { $env:DB_PASSWORD } else { "LifeLink@123" }

$timestamp = Get-Date -Format "yyyyMMdd-HHmmss"
$baseName = "goldenhour-$Database-$timestamp"
$rawSqlPath = Join-Path $OutputDir "$baseName.sql"
$gzPath = Join-Path $OutputDir "$baseName.sql.gz"
$shaPath = "$gzPath.sha256"

$prevPwd = $env:MYSQL_PWD
$startedAt = Get-Date

try {
    $env:MYSQL_PWD = $dbPass
    $dumpArgs = @(
        "-h", $dbHost,
        "-P", $dbPort,
        "-u", $dbUser,
        "--default-character-set=utf8mb4",
        "--single-transaction",
        "--routines",
        "--triggers",
        "--events",
        "--hex-blob",
        "--set-gtid-purged=OFF",
        "--no-tablespaces",
        "--result-file=$rawSqlPath"
    )
    if (-not [string]::IsNullOrWhiteSpace($SslMode)) {
        $dumpArgs += "--ssl-mode=$SslMode"
    }
    $dumpArgs += $Database

    Write-Host "[BACKUP] Dumping database '$Database' from $dbHost`:$dbPort..." -ForegroundColor Cyan
    & $mysqldump @dumpArgs
    if ($LASTEXITCODE -ne 0) {
        throw "mysqldump exited with code $LASTEXITCODE"
    }

    if (-not (Test-Path $rawSqlPath) -or (Get-Item $rawSqlPath).Length -lt 256) {
        throw "Generated SQL dump is missing or unexpectedly small: $rawSqlPath"
    }
    $hasDdl = Select-String -Path $rawSqlPath -Pattern "CREATE TABLE" -SimpleMatch -Quiet
    if (-not $hasDdl) {
        throw "Dump sanity check failed: no CREATE TABLE statements found in $rawSqlPath"
    }

    # GZip compress with buffered streams
    $inStream = [System.IO.File]::OpenRead($rawSqlPath)
    try {
        $outStream = [System.IO.File]::Create($gzPath)
        try {
            $gzStream = New-Object System.IO.Compression.GZipStream($outStream, [System.IO.Compression.CompressionLevel]::Optimal)
            try {
                $inStream.CopyTo($gzStream)
            } finally {
                $gzStream.Dispose()
            }
        } finally {
            $outStream.Dispose()
        }
    } finally {
        $inStream.Dispose()
    }

    Remove-Item $rawSqlPath -Force

    $hash = (Get-FileHash -Path $gzPath -Algorithm SHA256).Hash.ToLowerInvariant()
    "$hash  $(Split-Path -Leaf $gzPath)" | Set-Content -Path $shaPath -Encoding ASCII

    # Retention cleanup
    if ($RetainDays -gt 0) {
        $cutoff = (Get-Date).AddDays(-$RetainDays)
        Get-ChildItem -Path $OutputDir -Filter "goldenhour-*.sql.gz" | Where-Object { $_.LastWriteTime -lt $cutoff } | ForEach-Object {
            $sidecar = "$($_.FullName).sha256"
            Remove-Item $_.FullName -Force -ErrorAction SilentlyContinue
            if (Test-Path $sidecar) { Remove-Item $sidecar -Force -ErrorAction SilentlyContinue }
        }
    }

    $elapsed = [Math]::Round(((Get-Date) - $startedAt).TotalSeconds, 2)
    $sizeKb = [Math]::Round((Get-Item $gzPath).Length / 1KB, 2)
    Write-Host "[BACKUP] OK: $gzPath ($sizeKb KB) SHA256=$hash duration=${elapsed}s" -ForegroundColor Green
} finally {
    if (Test-Path $rawSqlPath) { Remove-Item $rawSqlPath -Force -ErrorAction SilentlyContinue }
    $env:MYSQL_PWD = $prevPwd
}
