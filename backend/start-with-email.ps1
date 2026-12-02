# ==========================================
# Start GoldenHour Backend with Email Configuration
# ==========================================
# This script loads environment variables from .env file
# and starts the Spring Boot application

Write-Host "🚀 Starting GoldenHour Backend with Email Configuration..." -ForegroundColor Green
Write-Host ""

# Check if .env file exists
if (-not (Test-Path ".env")) {
    Write-Host "❌ ERROR: .env file not found!" -ForegroundColor Red
    Write-Host ""
    Write-Host "Please create a .env file with your configuration:" -ForegroundColor Yellow
    Write-Host "  1. Copy .env.example to .env" -ForegroundColor Yellow
    Write-Host "  2. Add your Brevo API key" -ForegroundColor Yellow
    Write-Host "  3. Add your sender email" -ForegroundColor Yellow
    Write-Host ""
    exit 1
}

# Load environment variables from .env file
Write-Host "📝 Loading environment variables from .env..." -ForegroundColor Cyan
Get-Content .env | ForEach-Object {
    if ($_ -match '^\s*#' -or $_ -match '^\s*$') {
        # Skip comments and empty lines
        return
    }
    if ($_ -match '^([^=]+)=(.*)$') {
        $name = $matches[1].Trim()
        $value = $matches[2].Trim()
        [Environment]::SetEnvironmentVariable($name, $value, "Process")
        
        # Mask sensitive values in output
        if ($name -match 'KEY|PASSWORD|SECRET') {
            $maskedValue = $value.Substring(0, [Math]::Min(10, $value.Length)) + "***"
            Write-Host "  ✓ $name = $maskedValue" -ForegroundColor Gray
        } else {
            Write-Host "  ✓ $name = $value" -ForegroundColor Gray
        }
    }
}

Write-Host ""
Write-Host "✅ Environment variables loaded!" -ForegroundColor Green
Write-Host ""

# Check if Maven is installed
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Host "❌ ERROR: Maven not found!" -ForegroundColor Red
    Write-Host "Please install Maven and try again." -ForegroundColor Yellow
    exit 1
}

# Start Spring Boot application
Write-Host "🌟 Starting Spring Boot application..." -ForegroundColor Green
Write-Host "   Press Ctrl+C to stop" -ForegroundColor Gray
Write-Host ""
Write-Host "═══════════════════════════════════════════════════════════" -ForegroundColor DarkGray
Write-Host ""

mvn spring-boot:run
