# Starts CafeMatch locally: Spring Boot backend (8080) + Next.js frontend (3000), then opens the app.
#
#   Double-click "CafeMatch.cmd"      -> runs in the background, logs in .\logs, opens the browser
#   .\start.ps1                        -> same, but each server gets its own visible window
#   Double-click "Stop CafeMatch.cmd"  -> stops both
#
# Servers that are already running are left alone, so starting again just opens the link.

param([switch]$Background)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$envFile = Join-Path $root 'backend\.env'
$appUrl = 'http://localhost:3000/match'

if (-not (Test-Path $envFile)) {
    Copy-Item (Join-Path $root '.env.example') $envFile
    Write-Host "Created backend\.env - paste your API keys into it, then start CafeMatch again." -ForegroundColor Yellow
    notepad $envFile
    exit 1
}

$placesKey = (Get-Content $envFile | Where-Object { $_ -match '^\s*GOOGLE_PLACES_API_KEY\s*=\s*\S' })
if (-not $placesKey) {
    Write-Host "GOOGLE_PLACES_API_KEY is empty in backend\.env - cafe search will not work until you add it." -ForegroundColor Yellow
}

$shell = if (Get-Command pwsh -ErrorAction SilentlyContinue) { 'pwsh' } else { 'powershell' }

function Test-Port([int]$port) {
    [bool](Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

function Start-Server([string]$name, [string]$dir, [string]$command, [int]$port) {
    if (Test-Port $port) {
        Write-Host "$name is already running on port $port."
        return
    }
    Write-Host "Starting $name on http://localhost:$port ..."
    if ($Background) {
        $logs = Join-Path $root 'logs'
        New-Item -ItemType Directory -Force $logs | Out-Null
        $log = Join-Path $logs "$($name.ToLower()).log"
        # Hidden window; everything the server prints goes to logs\<name>.log.
        Start-Process $shell -WindowStyle Hidden -WorkingDirectory $dir `
            -ArgumentList '-NoProfile', '-Command', "$command *> '$log'"
    } else {
        Start-Process $shell -WorkingDirectory $dir `
            -ArgumentList '-NoExit', '-Command', "`$Host.UI.RawUI.WindowTitle = 'CafeMatch $name'; $command"
    }
}

if (-not (Test-Path (Join-Path $root 'frontend\node_modules'))) {
    Write-Host 'Installing frontend dependencies (first run only)...'
    Push-Location (Join-Path $root 'frontend')
    npm install
    Pop-Location
}

Start-Server 'Backend' (Join-Path $root 'backend') '.\mvnw.cmd spring-boot:run' 8080
Start-Server 'Frontend' (Join-Path $root 'frontend') 'npm run dev' 3000

Write-Host 'Waiting for CafeMatch to be ready (the first start takes about a minute)...'
$deadline = (Get-Date).AddMinutes(3)
$ready = $false
while ((Get-Date) -lt $deadline) {
    try {
        Invoke-WebRequest -Uri 'http://localhost:8080/api/health' -UseBasicParsing -TimeoutSec 2 | Out-Null
        Invoke-WebRequest -Uri 'http://localhost:3000' -UseBasicParsing -TimeoutSec 5 | Out-Null
        $ready = $true
        break
    } catch {
        Start-Sleep -Seconds 2
    }
}

if ($ready) {
    Write-Host "CafeMatch is running: $appUrl" -ForegroundColor Green
    Start-Process $appUrl
} else {
    $where = if ($Background) { "the logs in $(Join-Path $root 'logs')" } else { 'the two new windows' }
    Write-Host "CafeMatch is taking a while to start - check $where for errors." -ForegroundColor Yellow
    if ($Background) { Read-Host 'Press Enter to close' | Out-Null }
}
