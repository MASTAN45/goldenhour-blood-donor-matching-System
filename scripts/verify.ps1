# Lifelink Full Suite Verification Script (PowerShell)
# Enforces the Verification Pipeline: Backend test-compile -> Backend test -> Frontend check-config & lint -> Frontend test -> Frontend build
# Stops immediately on any failure with exit code 1.

$ErrorActionPreference = "Stop"

function Print-Banner($step, $title) {
    Write-Host ""
    Write-Host "============================================================" -ForegroundColor Cyan
    Write-Host " [STEP $step] $title" -ForegroundColor Cyan
    Write-Host "============================================================" -ForegroundColor Cyan
}

function Assert-Success($stageName, $specificErrorMessage = "", $exitCode = $LASTEXITCODE) {
    if ($exitCode -ne 0) {
        Write-Host ""
        Write-Host "❌ FAILED: $stageName (exit code $exitCode)" -ForegroundColor Red
        if ($specificErrorMessage -ne "") {
            Write-Host "Root cause: $specificErrorMessage" -ForegroundColor Red
        }
        Write-Host "Verification aborted. Fix the failure before committing." -ForegroundColor Red
        exit 1
    }
    Write-Host "✅ PASSED: $stageName" -ForegroundColor Green
}

# Resolve repository root safely (supports both running as script and interactive terminal paste)
$repoRoot = $null
if ($PSScriptRoot) {
    try { $repoRoot = Split-Path -Parent $PSScriptRoot } catch {}
}
if (-not $repoRoot -or -not (Test-Path "$repoRoot/backend/pom.xml")) {
    if (Test-Path "backend/pom.xml") {
        $repoRoot = (Get-Location).Path
    } elseif (Test-Path "../backend/pom.xml") {
        $repoRoot = (Split-Path -Parent (Get-Location).Path)
    }
}
if (-not $repoRoot -or -not (Test-Path "$repoRoot/backend/pom.xml")) {
    Write-Host "❌ ERROR: Cannot locate repository root with backend/pom.xml from $(Get-Location)." -ForegroundColor Red
    Write-Host "Usage: In PowerShell: .\scripts\verify.ps1 | In Command Prompt: scripts\verify.cmd" -ForegroundColor Yellow
    exit 1
}

$startTime = Get-Date

Write-Host "Starting GoldenHour Lifelink Verification Pipeline..." -ForegroundColor Yellow
Write-Host "Repository root: $repoRoot" -ForegroundColor Gray

# Stage 1: Backend test-compile
Print-Banner "1/5" "Compiling Backend Test Sources"
Push-Location "$repoRoot/backend"
$compileLines = & mvn -B test-compile 2>&1
$code = $LASTEXITCODE
Pop-Location
if ($code -ne 0) {
    Write-Host ($compileLines | Out-String)
    $firstErr = ($compileLines | Where-Object { $_ -match "\[ERROR\]\s+.*\.java:" } | Select-Object -First 1)
    if (-not $firstErr) {
        $firstErr = ($compileLines | Where-Object { $_ -match "\[ERROR\]" } | Select-Object -First 1)
    }
    Write-Host "test sources do not compile: $firstErr" -ForegroundColor Red
    Assert-Success "Backend Test Compile" "test sources do not compile: $firstErr" $code
}
Write-Host "✅ PASSED: Backend Test Compile" -ForegroundColor Green

# Stage 2: Backend tests
Print-Banner "2/5" "Running Backend Integration & Unit Tests"
Push-Location "$repoRoot/backend"
mvn -B test
$code = $LASTEXITCODE
Pop-Location

# Check for slow tests exceeding 30 seconds
$slowTests = @()
Get-ChildItem -Path "$repoRoot/backend/target/surefire-reports/TEST-*.xml" -ErrorAction SilentlyContinue | ForEach-Object {
    try {
        [xml]$xml = Get-Content $_.FullName
        foreach ($case in $xml.testsuite.testcase) {
            $timeStr = $case.time
            if ($timeStr) {
                $timeSec = [double]::Parse($timeStr, [System.Globalization.CultureInfo]::InvariantCulture)
                if ($timeSec -gt 30.0) {
                    $slowTests += [PSCustomObject]@{
                        Class = $case.classname
                        Method = $case.name
                        Seconds = $timeSec
                    }
                }
            }
        }
    } catch {}
}
if ($slowTests.Count -gt 0) {
    Write-Host "⚠️ WARNING: The following tests exceeded 30 seconds:" -ForegroundColor Yellow
    foreach ($st in $slowTests) {
        Write-Host "  - $($st.Class).$($st.Method): $($st.Seconds)s" -ForegroundColor Yellow
    }
}

Assert-Success "Backend Test Suite" "Backend tests failed. Inspect Surefire reports in backend/target/surefire-reports." $code

# Stage 3: Frontend config guard & lint
Print-Banner "3/5" "Verifying Frontend Test Configuration & Linting"
Push-Location "$repoRoot/frontend"
npm run check:test-config
$codeConfig = $LASTEXITCODE
if ($codeConfig -ne 0) {
    Pop-Location
    Assert-Success "Frontend Test Config Guard" "Vitest configuration or hook scoping rule violated." $codeConfig
}
npm run lint
$codeLint = $LASTEXITCODE
Pop-Location
Assert-Success "Frontend Lint" "Linter reported issues." $codeLint

# Stage 4: Frontend Vitest test suites
Print-Banner "4/5" "Running Frontend Vitest Test Suites"
Push-Location "$repoRoot/frontend"
npm test
$code = $LASTEXITCODE
Pop-Location
Assert-Success "Frontend Vitest Suites" "One or more Vitest suites failed." $code

# Stage 5: Frontend production build
Print-Banner "5/5" "Verifying Frontend Production Build"
Push-Location "$repoRoot/frontend"
npm run build
$code = $LASTEXITCODE
Pop-Location
Assert-Success "Frontend Production Build" "Vite build failed." $code

$duration = [math]::Round(((Get-Date) - $startTime).TotalSeconds, 1)

Write-Host ""
Write-Host "============================================================" -ForegroundColor Green
Write-Host " 🎉 ALL VERIFICATION STAGES PASSED SUCCESSFULLY in ${duration}s" -ForegroundColor Green
Write-Host " Backend: Test sources compiled & all tests green" -ForegroundColor Green
Write-Host " Frontend: Config verified, all suites green, build clean" -ForegroundColor Green
Write-Host "============================================================" -ForegroundColor Green
exit 0
