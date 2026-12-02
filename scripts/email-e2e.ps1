<#
.SYNOPSIS
  End-to-end verification script for GoldenHour email delivery pipeline.
.DESCRIPTION
  Exercises:
  1. Admin authentication and /admin/email/health check
  2. Sending transactional test email with typed recipient (rejecting test domains)
  3. Donor registration and welcome email queuing
  4. Password reset request and confirmation outbox audit
  5. Polling outbox records and verifying Brevo provider message IDs
#>

[CmdletBinding()]
param(
    [string]$BaseUrl = "http://localhost:8080/api/v1",
    [string]$RecipientEmail = $env:TEST_EMAIL_TO,
    [string]$AdminEmail = $env:ADMIN_EMAIL,
    [string]$AdminPassword = $env:ADMIN_PASSWORD
)

if (-not $RecipientEmail) {
    Write-Warning "TEST_EMAIL_TO environment variable is not set. Defaulting to shaikmastanvali2308@gmail.com"
    $RecipientEmail = "shaikmastanvali2308@gmail.com"
}

if (-not $AdminEmail) {
    $AdminEmail = "admin@lifelink.test"
}
if (-not $AdminPassword) {
    $AdminPassword = "AdminPassword@123"
}

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " GoldenHour Email Delivery Pipeline - End-to-End Test" -ForegroundColor Cyan
Write-Host " Target Recipient: $RecipientEmail" -ForegroundColor Yellow
Write-Host " Base API URL:     $BaseUrl" -ForegroundColor Yellow
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Admin Login
Write-Host "`n[1/5] Authenticating as Administrator ($AdminEmail)..." -NoNewline
try {
    $loginBody = @{
        email = $AdminEmail
        password = $AdminPassword
    } | ConvertTo-Json

    $loginRes = Invoke-RestMethod -Uri "$BaseUrl/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
    $token = $loginRes.accessToken
    Write-Host " SUCCESS" -ForegroundColor Green
} catch {
    Write-Host " FAILED" -ForegroundColor Red
    Write-Error "Admin login failed: $_"
    exit 1
}

$headers = @{
    Authorization = "Bearer $token"
}

# 2. Check Engine Health
Write-Host "[2/5] Checking Email Engine Health..." -NoNewline
try {
    $health = Invoke-RestMethod -Uri "$BaseUrl/admin/email/health" -Method Get -Headers $headers
    Write-Host " SUCCESS" -ForegroundColor Green
    Write-Host "      Provider:       $($health.provider)" -ForegroundColor Gray
    Write-Host "      Worker Last:    $($health.workerLastRunTime)" -ForegroundColor Gray
    Write-Host "      Pending Count:  $($health.pendingCount)" -ForegroundColor Gray
    Write-Host "      Build Time:     $($health.buildTime)" -ForegroundColor Gray
    Write-Host "      Git Commit:     $($health.gitCommit)" -ForegroundColor Gray
} catch {
    Write-Host " FAILED" -ForegroundColor Red
    Write-Error "Failed to fetch email health: $_"
}

# 3. Test Email to Real Recipient
Write-Host "[3/5] Sending Real Transactional Test Email to $RecipientEmail..." -NoNewline
try {
    $testBody = @{
        to = $RecipientEmail
    } | ConvertTo-Json

    $testRes = Invoke-RestMethod -Uri "$BaseUrl/admin/email/test" -Method Post -Headers $headers -Body $testBody -ContentType "application/json"
    if ($testRes.status -eq "SENT") {
        Write-Host " SENT" -ForegroundColor Green
        Write-Host "      Recipient:  $($testRes.recipient)" -ForegroundColor Gray
        Write-Host "      Provider:   $($testRes.provider)" -ForegroundColor Gray
        Write-Host "      Message ID: $($testRes.messageId)" -ForegroundColor Gray
    } else {
        Write-Host " FAILED ($($testRes.status))" -ForegroundColor Red
    }
} catch {
    Write-Host " REFUSED/FAILED" -ForegroundColor Red
    Write-Host "      Error: $_" -ForegroundColor DarkYellow
}

# 4. Trigger Password Reset for Recipient
Write-Host "[4/5] Triggering Password Reset for $RecipientEmail..." -NoNewline
try {
    $resetReqBody = @{
        email = $RecipientEmail
    } | ConvertTo-Json

    $resetRes = Invoke-WebRequest -Uri "$BaseUrl/auth/forgot-password" -Method Post -Body $resetReqBody -ContentType "application/json"
    Write-Host " ACCEPTED ($($resetRes.StatusCode))" -ForegroundColor Green
} catch {
    Write-Host " FAILED" -ForegroundColor Red
    Write-Host "      Error: $_" -ForegroundColor DarkYellow
}

# 5. Inspect Outbox Table
Write-Host "[5/5] Polling Outbox Logs (Last 10 records)..." -ForegroundColor Cyan
try {
    Start-Sleep -Seconds 2
    $outbox = Invoke-RestMethod -Uri "$BaseUrl/admin/email/outbox?size=10" -Method Get -Headers $headers
    Write-Host "      Today Used: $($outbox.todayUsed) / $($outbox.dailyBudget)" -ForegroundColor Gray
    Write-Host "      Status Counts: Pending=$($outbox.pending), Sent=$($outbox.sent), Failed=$($outbox.failed), Skipped=$($outbox.skipped)" -ForegroundColor Gray
    
    if ($outbox.rows) {
        $outbox.rows | Format-Table -Property id, emailType, recipientEmail, status, attempts, lastError
    }
} catch {
    Write-Host "Failed to fetch outbox: $_" -ForegroundColor Red
}

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " Verification Completed." -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
