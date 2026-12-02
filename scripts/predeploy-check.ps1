# GoldenHour Pre-Deployment Release Gate
# Verifies tracked git secrets hygiene, frontend strict HTTPS/WSS build + secret scan + npm audit,
# and backend compilation + core security test suites. Never weakens or skips checks.

param(
    [switch]$IncludeFullBackendSuite,
    [switch]$RunOwaspDependencyCheck,
    [string]$ProdApiUrl = "https://api.goldenhour.example/api/v1",
    [string]$ProdWsUrl = "wss://api.goldenhour.example/ws"
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot

try {
    Write-Host "=== [1/4] Checking git-tracked files for accidental secrets ===" -ForegroundColor Cyan
    $tracked = git ls-files
    $forbidden = $tracked | Where-Object {
        ($_ -match '(^|/)\.env($|\.)' -and $_ -notmatch '\.env\.example$') -or
        $_ -match '\.(pem|key|p12|jks|sql\.gz|dump)$' -or
        ($_ -match '(^|/)application-local\.properties$')
    }
    if ($forbidden) {
        throw "Forbidden secret/key/dump files tracked in git: $($forbidden -join ', ')"
    }
    Write-Host "PASS: Zero forbidden secret or dump files tracked by git." -ForegroundColor Green

    Write-Host "=== [2/4] Frontend config, lint, strict HTTPS/WSS prod build, and secret scan ===" -ForegroundColor Cyan
    Push-Location "$repoRoot/frontend"
    $prevApi = $env:VITE_API_URL
    $prevWs = $env:VITE_WS_URL
    $prevDemo = $env:VITE_SHOW_DEMO_LOGINS
    try {
        npm run check:test-config
        if ($LASTEXITCODE -ne 0) { throw "check:test-config failed" }

        npm run lint
        if ($LASTEXITCODE -ne 0) { throw "oxlint failed" }

        $env:VITE_API_URL = $ProdApiUrl
        $env:VITE_WS_URL = $ProdWsUrl
        $env:VITE_SHOW_DEMO_LOGINS = "false"
        npm run build
        if ($LASTEXITCODE -ne 0) { throw "Production HTTPS/WSS build or dist/ scan-secrets failed" }

        npm test
        if ($LASTEXITCODE -ne 0) { throw "Frontend Vitest suite failed" }

        npm audit --omit=dev --audit-level=high
        if ($LASTEXITCODE -ne 0) { throw "npm production dependency audit found HIGH/CRITICAL issues" }
    } finally {
        $env:VITE_API_URL = $prevApi
        $env:VITE_WS_URL = $prevWs
        $env:VITE_SHOW_DEMO_LOGINS = $prevDemo
        Pop-Location
    }
    Write-Host "PASS: Frontend release gates green." -ForegroundColor Green

    Write-Host "=== [3/4] Backend security verification ===" -ForegroundColor Cyan
    Push-Location "$repoRoot/backend"
    try {
        $env:PATH = "C:\Windows\System32;$env:PATH"
        if ($IncludeFullBackendSuite) {
            mvn -B test
        } else {
            mvn -B test "-Dtest=ProductionStartupGuardTest,ProdProfileSecurityTest,QueryParameterSafetyTest,DtoBoundaryAndValidationTest,PiiMaskingLogbackTest,AdminTotpServiceTest,AdminTotpIntegrationTest,AuthTokenAndThrottleIntegrationTest,IDORMatrixIntegrationTest,PasswordResetSecurityTest,TransportErrorsAndProdProfileTest,RateLimitProductionTest,InputValidationFuzzIntegrationTest,SchemaMatchesEntitiesTest"
        }
        if ($LASTEXITCODE -ne 0) { throw "Backend security test suite failed" }

        if ($RunOwaspDependencyCheck) {
            mvn -B org.owasp:dependency-check-maven:check
            if ($LASTEXITCODE -ne 0) { throw "OWASP Dependency-Check failed (CVSS >= 7)" }
        }
    } finally {
        Pop-Location
    }
    Write-Host "PASS: Backend security suites passed." -ForegroundColor Green

    Write-Host "=== [4/4] Release readiness check complete ===" -ForegroundColor Green
} finally {
    Pop-Location
}
