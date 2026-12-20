<#
.SYNOPSIS
  Starts the SkillMatch stack locally (non-Docker dev mode) on Windows.
  Infrastructure (postgres, mongo, rabbitmq) is started via Docker Compose if available.

.PARAMETER Background
  Exit immediately after launching child processes instead of waiting for Ctrl+C.
#>
[CmdletBinding()]
param(
    [switch]$Background
)

$ErrorActionPreference = 'Stop'

$ScriptDir = $PSScriptRoot
$RootDir = (Resolve-Path (Join-Path $ScriptDir '..\..')).Path
$RunDir = Join-Path $RootDir '.run'
$LogDir = Join-Path $RunDir 'logs'
New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

# Load .env (or .env.example) into process environment
$envFile = Join-Path $RootDir '.env'
if (-not (Test-Path $envFile)) {
    $envFile = Join-Path $RootDir '.env.example'
}
if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -eq '' -or $line.StartsWith('#')) { return }
        $idx = $line.IndexOf('=')
        if ($idx -gt 0) {
            $k = $line.Substring(0, $idx).Trim()
            $v = $line.Substring($idx + 1).Trim()
            [Environment]::SetEnvironmentVariable($k, $v, 'Process')
        }
    }
}

$env:EUREKA_REGISTER = if ($env:EUREKA_REGISTER_FULL) { $env:EUREKA_REGISTER_FULL } else { 'true' }
$env:EUREKA_FETCH = if ($env:EUREKA_FETCH_FULL) { $env:EUREKA_FETCH_FULL } else { 'true' }
if (-not $env:EUREKA_URL) { $env:EUREKA_URL = 'http://localhost:8761/eureka/' }
if (-not $env:GATEWAY_PORT) { $env:GATEWAY_PORT = '8090' }
if (-not $env:JWT_SECRET) { $env:JWT_SECRET = 'dev-only-skillmatch-jwt-secret-2026-change-me-0123456789abcdef-0123456789' }
if (-not $env:MESSAGING_ENABLED) { $env:MESSAGING_ENABLED = 'true' }

$mongoUser = if ($env:MONGO_USER) { $env:MONGO_USER } else { 'skillmatch' }
$mongoPass = if ($env:MONGO_PASSWORD) { $env:MONGO_PASSWORD } else { 'skillmatch' }
$mongoHost = if ($env:MONGO_HOST) { $env:MONGO_HOST } else { 'localhost' }
$mongoPort = if ($env:MONGO_PORT) { $env:MONGO_PORT } else { '27017' }
$mongoAuthDb = if ($env:MONGO_AUTH_DATABASE) { $env:MONGO_AUTH_DATABASE } else { 'admin' }
$mongoDb = if ($env:MONGO_DATABASE) { $env:MONGO_DATABASE } else { 'commun_notifications' }

if (-not $env:MONGODB_URI) {
    $env:MONGODB_URI = "mongodb://${mongoUser}:${mongoPass}@${mongoHost}:${mongoPort}/${mongoDb}?authSource=${mongoAuthDb}"
}
if (-not $env:MESSAGERIE_MONGODB_URI) {
    $env:MESSAGERIE_MONGODB_URI = "mongodb://${mongoUser}:${mongoPass}@${mongoHost}:${mongoPort}/messagerie_db?authSource=${mongoAuthDb}"
}
if (-not $env:TESTS_MONGODB_URI) {
    $env:TESTS_MONGODB_URI = "mongodb://${mongoUser}:${mongoPass}@${mongoHost}:${mongoPort}/tests_db?authSource=${mongoAuthDb}"
}

$Services = @(
    'commun-service',
    'offres-service',
    'profils-service',
    'entreprises-service',
    'tests-service',
    'alertes-service',
    'messagerie-service'
)

function Start-SkillMatchProcess {
    param(
        [string]$Name,
        [string]$WorkDir,
        [string]$FilePath,
        [string[]]$ArgumentList
    )
    $pidFile = Join-Path $RunDir "$Name.pid"
    $logOut = Join-Path $LogDir "$Name.log"
    $logErr = Join-Path $LogDir "$Name.err.log"

    if (Test-Path $pidFile) {
        $existingPid = (Get-Content $pidFile -ErrorAction SilentlyContinue | Out-String).Trim()
        if ($existingPid -match '^\d+$' -and (Get-Process -Id ([int]$existingPid) -ErrorAction SilentlyContinue)) {
            Write-Host "[SKIP] $Name already running (PID $existingPid)"
            return
        }
    }

    Write-Host "[START] $Name -> $logOut"
    $proc = Start-Process -FilePath $FilePath -ArgumentList $ArgumentList -WorkingDirectory $WorkDir `
        -RedirectStandardOutput $logOut -RedirectStandardError $logErr -WindowStyle Hidden -PassThru
    Set-Content -Path $pidFile -Value $proc.Id -Encoding Ascii
}

function Wait-ForUrl {
    param([string]$Name, [string]$Url, [int]$MaxWaitSeconds = 90)
    Write-Host -NoNewline "Waiting for $Name ($Url)"
    $elapsed = 0
    while ($elapsed -lt $MaxWaitSeconds) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 3 -ErrorAction Stop
            if ($resp.StatusCode -ge 200 -and $resp.StatusCode -lt 300) {
                Write-Host ' UP'
                return $true
            }
        } catch {}
        Write-Host -NoNewline '.'
        Start-Sleep -Seconds 2
        $elapsed += 2
    }
    Write-Host " TIMEOUT after ${MaxWaitSeconds}s"
    return $false
}

# Start infra stores via Docker Compose if available
if (Get-Command docker -ErrorAction SilentlyContinue) {
    Write-Host '[INFRA] Starting Postgres, MongoDB and RabbitMQ via docker compose (waiting for health)...'
    Push-Location $RootDir
    try {
        & docker compose up -d --wait postgres mongo rabbitmq
        if ($LASTEXITCODE -ne 0) {
            Write-Warning 'Could not start/verify PostgreSQL, MongoDB or RabbitMQ; continuing anyway.'
        }
    } finally {
        Pop-Location
    }
}

# 1. Start Eureka Discovery Server first
Start-SkillMatchProcess 'discovery-service' (Join-Path $RootDir 'Backend\discovery-service') 'mvn.cmd' @('-q', 'spring-boot:run')
Wait-ForUrl 'discovery-service' 'http://localhost:8761/actuator/health' 120 | Out-Null

# 2. Start business microservices
foreach ($svc in $Services) {
    Start-SkillMatchProcess $svc (Join-Path $RootDir "Backend\$svc") 'mvn.cmd' @('-q', 'spring-boot:run')
}

# 3. Start API Gateway
Start-SkillMatchProcess 'api-gateway' (Join-Path $RootDir 'Backend\api-gateway') 'mvn.cmd' @('-q', 'spring-boot:run')

# 4. Start Angular Frontend
$frontendDir = Join-Path $RootDir 'Frontend'
if (-not (Test-Path (Join-Path $frontendDir 'node_modules'))) {
    Write-Host '[FRONTEND] Installing npm dependencies...'
    Push-Location $frontendDir
    try {
        & npm.cmd install
    } finally {
        Pop-Location
    }
}
Start-SkillMatchProcess 'frontend' $frontendDir 'npx.cmd' @('ng', 'serve', '--port', '4200')

Write-Host ''
Write-Host '=== SkillMatch stack launching ==='
Write-Host '  Eureka:     http://localhost:8761'
Write-Host "  Gateway:    http://localhost:$($env:GATEWAY_PORT)"
Write-Host "  Swagger UI: http://localhost:$($env:GATEWAY_PORT)/swagger-ui.html"
Write-Host '  Frontend:   http://localhost:4200'
Write-Host "  Logs:       $LogDir\*.log"
Write-Host '  Stop all:   .\scripts\windows\stop-all.ps1'
Write-Host ''

if ($Background) {
    exit 0
}

Write-Host 'Press Ctrl+C to stop all services...'
try {
    while ($true) { Start-Sleep -Seconds 2 }
} finally {
    Write-Host ''
    Write-Host 'Stopping all SkillMatch processes...'
    & (Join-Path $ScriptDir 'stop-all.ps1')
}
