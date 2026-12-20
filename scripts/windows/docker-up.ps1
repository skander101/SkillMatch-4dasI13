<#
.SYNOPSIS
  Builds (if needed), starts, and verifies the entire SkillMatch Docker Compose stack on Windows.

.PARAMETER NoBuild
  Skip building images (use existing local images).

.PARAMETER BuildMode
  Build strategy: auto (default), local, or docker.
    auto   - uses local Maven JAR build if mvn is installed, else sequential docker compose build
    local  - builds JARs via local Maven (reuses ~/.m2 cache) and packages into eclipse-temurin:17-jre
    docker - builds each backend service sequentially via docker compose build

.PARAMETER SkipVerify
  Skip post-startup endpoint and auth verification.

.PARAMETER Logs
  Follow container logs after startup and verification.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File .\scripts\windows\docker-up.ps1
  .\scripts\windows\docker-up.ps1 -NoBuild
  .\scripts\windows\docker-up.ps1 -BuildMode docker -Logs
#>
[CmdletBinding()]
param(
    [switch]$NoBuild,
    [ValidateSet('auto', 'local', 'docker')]
    [string]$BuildMode = 'auto',
    [switch]$SkipVerify,
    [switch]$Logs
)

$ErrorActionPreference = 'Stop'

$RootDir = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Set-Location $RootDir

$BackendServices = @(
    @{ Name = 'discovery-service';   Port = 8761 },
    @{ Name = 'commun-service';      Port = 8087 },
    @{ Name = 'offres-service';      Port = 8081 },
    @{ Name = 'profils-service';     Port = 8082 },
    @{ Name = 'entreprises-service'; Port = 8083 },
    @{ Name = 'tests-service';       Port = 8084 },
    @{ Name = 'alertes-service';     Port = 8085 },
    @{ Name = 'messagerie-service';  Port = 8086 },
    @{ Name = 'api-gateway';         Port = 8090 }
)

$PostgresDbs = @('offres_db', 'entreprises_db', 'alertes_db', 'keycloak_db')

function Read-EnvVar {
    param([string]$Key, [string]$Default)
    $envPath = Join-Path $RootDir '.env'
    if (Test-Path $envPath) {
        $match = Get-Content $envPath | Where-Object { $_ -match "^$([regex]::Escape($Key))=" } | Select-Object -Last 1
        if ($match) {
            $value = $match.Substring($Key.Length + 1).Trim()
            if ($value -ne '') { return $value }
        }
    }
    return $Default
}

function Get-EnvOrDefault {
    param([string]$Key, [string]$Default)
    $existing = [Environment]::GetEnvironmentVariable($Key)
    if (-not [string]::IsNullOrEmpty($existing)) { return $existing }
    return (Read-EnvVar -Key $Key -Default $Default)
}

function Test-PortInUse {
    param([int]$Port)
    try {
        $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $Port)
        $listener.Start()
        $listener.Stop()
        return $false
    } catch {
        return $true
    }
}

function Test-ContainerOwnsPort {
    param([string]$Service, [int]$Port)
    try {
        $lines = & docker compose ps --format '{{.Service}} {{.Ports}}' 2>$null
        if ($LASTEXITCODE -ne 0 -or -not $lines) { return $false }
        foreach ($line in $lines) {
            if ($line -match "^$([regex]::Escape($Service))\s" -and $line -match "[:\.]$Port->") {
                return $true
            }
        }
    } catch {}
    return $false
}

function Test-Prerequisites {
    Write-Host '[1/5] Checking prerequisites...'
    if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
        throw 'docker is not installed or not in PATH. Install Docker Desktop for Windows.'
    }
    & docker compose version | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "Docker Compose v2 ('docker compose') is not available."
    }
    & docker info 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw 'Docker daemon is not running or not accessible. Start Docker Desktop and retry.'
    }

    $envFile = Join-Path $RootDir '.env'
    $envExample = Join-Path $RootDir '.env.example'
    if (-not (Test-Path $envFile)) {
        if (Test-Path $envExample) {
            Write-Host '[ENV] Creating .env from .env.example...'
            Copy-Item $envExample $envFile
        } else {
            Write-Warning 'No .env or .env.example found; using docker-compose.yml defaults.'
        }
    }
}

function Initialize-Ports {
    $script:MysqlPort = [int](Get-EnvOrDefault 'MYSQL_PORT' '3306')
    $script:PostgresPort = [int](Get-EnvOrDefault 'POSTGRES_PORT' '5432')
    $script:MongoPort = [int](Get-EnvOrDefault 'MONGO_PORT' '27017')
    $script:RabbitPort = [int](Get-EnvOrDefault 'RABBITMQ_PORT' '5673')
    $script:RabbitMgmtPort = [int](Get-EnvOrDefault 'RABBITMQ_MANAGEMENT_PORT' '15673')
    $script:KeycloakPort = [int](Get-EnvOrDefault 'KEYCLOAK_PORT' '8091')
    $script:EurekaPort = [int](Get-EnvOrDefault 'EUREKA_PORT' '8761')
    $script:GatewayPort = [int](Get-EnvOrDefault 'GATEWAY_PORT' '8090')
    $script:KeycloakRealm = Read-EnvVar 'KEYCLOAK_REALM' 'skillmatch'
    $script:KeycloakClientId = Read-EnvVar 'KEYCLOAK_CLIENT_ID' 'skillmatch-frontend'
    $script:PostgresUser = Read-EnvVar 'POSTGRES_USER' 'skillmatch'
    $script:PostgresDb = Read-EnvVar 'POSTGRES_DB' 'postgres'

    if ((Test-PortInUse $script:MysqlPort) -and -not (Test-ContainerOwnsPort 'mysql' $script:MysqlPort)) {
        $candidate = $script:MysqlPort + 1
        while (Test-PortInUse $candidate) { $candidate++ }
        Write-Host "[PORT] Host port $($script:MysqlPort) is already in use (likely local MySQL/XAMPP)."
        Write-Host "       Using MYSQL_PORT=$candidate for this Docker stack (internal container traffic still uses mysql:3306)."
        $env:MYSQL_PORT = "$candidate"
        $script:MysqlPort = $candidate
    }

    $checks = @(
        @{ Service = 'postgres';          Port = $script:PostgresPort },
        @{ Service = 'mongo';             Port = $script:MongoPort },
        @{ Service = 'rabbitmq';          Port = $script:RabbitPort },
        @{ Service = 'rabbitmq';          Port = $script:RabbitMgmtPort },
        @{ Service = 'keycloak';          Port = $script:KeycloakPort },
        @{ Service = 'discovery-service'; Port = $script:EurekaPort },
        @{ Service = 'api-gateway';       Port = $script:GatewayPort },
        @{ Service = 'frontend';          Port = 4200 }
    )
    foreach ($c in $checks) {
        if ((Test-PortInUse $c.Port) -and -not (Test-ContainerOwnsPort $c.Service $c.Port)) {
            Write-Warning "Host port $($c.Port) (for $($c.Service)) appears to be in use by another process."
        }
    }
}

function Build-BackendLocal {
    Write-Host '[BUILD] Local Maven mode (reuses ~/.m2/repository across all 9 backend services)...'
    $m2Repo = Join-Path $env:USERPROFILE '.m2\repository'
    $offlineOk = Test-Path $m2Repo

    foreach ($svc in $BackendServices) {
        $name = $svc.Name
        $port = $svc.Port
        $pom = Join-Path $RootDir "Backend\$name\pom.xml"
        $jarDir = Join-Path $RootDir "Backend\$name\target"

        Write-Host "  -> Building JAR for $name..."
        $built = $false
        if ($offlineOk) {
            & mvn -o -q -f $pom -DskipTests package
            if ($LASTEXITCODE -eq 0) {
                $built = $true
            } else {
                Write-Host "     (offline cache incomplete for $name, retrying online...)"
            }
        }
        if (-not $built) {
            & mvn -q -f $pom -DskipTests package
            if ($LASTEXITCODE -ne 0) {
                throw "Maven build failed for $name"
            }
        }

        $jarFile = Get-ChildItem -Path $jarDir -Filter '*.jar' -File |
            Where-Object { $_.Name -notlike '*.original' } |
            Select-Object -First 1
        if (-not $jarFile) {
            throw "No runnable JAR found in $jarDir"
        }

        Write-Host "  -> Packaging Docker image skillmatch-${name}:latest (port $port)..."
        $tmpDockerfile = Join-Path $env:TEMP "skillmatch-$name.Dockerfile"
        $dockerfileContent = @(
            'FROM eclipse-temurin:17-jre',
            'RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*',
            'WORKDIR /app',
            "COPY $($jarFile.Name) app.jar",
            "EXPOSE $port",
            'ENTRYPOINT ["java", "-jar", "/app/app.jar"]'
        ) -join "`n"
        Set-Content -Path $tmpDockerfile -Value $dockerfileContent -Encoding Ascii -NoNewline
        try {
            & docker build -t "skillmatch-${name}:latest" -f $tmpDockerfile $jarDir
            if ($LASTEXITCODE -ne 0) {
                throw "Docker build failed for $name"
            }
        } finally {
            Remove-Item -Path $tmpDockerfile -ErrorAction SilentlyContinue
        }
    }
}

function Build-BackendDockerSequential {
    Write-Host '[BUILD] Sequential Docker mode (prevents parallel Maven DNS/network collisions)...'
    foreach ($svc in $BackendServices) {
        $name = $svc.Name
        Write-Host "  -> docker compose build $name"
        & docker compose build $name
        if ($LASTEXITCODE -ne 0) {
            throw "docker compose build failed for $name"
        }
    }
}

function Build-Images {
    if ($NoBuild) {
        Write-Host '[2/5] Skipping image build (-NoBuild).'
        return
    }

    Write-Host "[2/5] Building Docker images (mode: $BuildMode)..."
    $mode = $BuildMode
    if ($mode -eq 'auto') {
        if (Get-Command mvn -ErrorAction SilentlyContinue) {
            $mode = 'local'
        } else {
            Write-Host '[INFO] Maven (mvn) not found locally; falling back to sequential Docker builds.'
            $mode = 'docker'
        }
    }

    if ($mode -eq 'local') {
        Build-BackendLocal
    } else {
        Build-BackendDockerSequential
    }

    Write-Host '  -> Building frontend image...'
    & docker compose build frontend
    if ($LASTEXITCODE -ne 0) {
        throw 'docker compose build failed for frontend'
    }
}

function Ensure-PostgresDatabases {
    Write-Host '[3/5] Starting core infrastructure and ensuring PostgreSQL databases exist...'
    & docker compose up -d --no-build --wait postgres mongo mysql rabbitmq
    if ($LASTEXITCODE -ne 0) {
        throw 'Failed to start core infrastructure containers'
    }

    foreach ($db in $PostgresDbs) {
        $exists = (& docker compose exec -T postgres psql -U $script:PostgresUser -d $script:PostgresDb -tAc "SELECT 1 FROM pg_database WHERE datname='$db'" 2>$null | Out-String).Trim()
        if ($exists -ne '1') {
            Write-Host "  -> Creating missing PostgreSQL database: $db"
            & docker compose exec -T postgres psql -U $script:PostgresUser -d $script:PostgresDb -c "CREATE DATABASE $db;" | Out-Null
            if ($LASTEXITCODE -ne 0) {
                throw "Failed to create PostgreSQL database $db"
            }
        }
    }
}

function Start-Stack {
    Write-Host '[4/5] Starting all SkillMatch containers and waiting for healthchecks...'
    & docker compose up -d --no-build --wait
    if ($LASTEXITCODE -ne 0) {
        throw 'docker compose up failed'
    }
}

function Wait-ForHttp {
    param(
        [string]$Label,
        [string]$Url,
        [string]$ExpectedRegex,
        [int]$MaxWaitSeconds = 60
    )
    $elapsed = 0
    $code = '000'
    while ($elapsed -lt $MaxWaitSeconds) {
        try {
            $resp = Invoke-WebRequest -Uri $Url -UseBasicParsing -MaximumRedirection 0 -TimeoutSec 5 -ErrorAction Stop
            $code = [string][int]$resp.StatusCode
        } catch {
            if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
                $code = [string][int]$_.Exception.Response.StatusCode
            } else {
                $code = '000'
            }
        }
        if ($code -match $ExpectedRegex) {
            Write-Host ("  [PASS] {0,-34} (HTTP {1}) {2}" -f $Label, $code, $Url)
            return $true
        }
        Start-Sleep -Seconds 2
        $elapsed += 2
    }
    Write-Host ("  [FAIL] {0,-34} (HTTP {1}, expected {2}) {3}" -f $Label, $code, $ExpectedRegex, $Url)
    return $false
}

function Verify-Stack {
    if ($SkipVerify) {
        Write-Host '[5/5] Skipping verification (-SkipVerify).'
        return
    }

    Write-Host '[5/5] Verifying running containers and endpoints...'
    Write-Host ''
    & docker compose ps
    Write-Host ''

    $failed = 0
    if (-not (Wait-ForHttp 'Frontend' 'http://localhost:4200/' '^200$' 60)) { $failed++ }
    if (-not (Wait-ForHttp 'API Gateway health' "http://localhost:$($script:GatewayPort)/actuator/health" '^200$' 60)) { $failed++ }
    if (-not (Wait-ForHttp 'Eureka health' "http://localhost:$($script:EurekaPort)/actuator/health" '^200$' 60)) { $failed++ }
    if (-not (Wait-ForHttp 'Keycloak OIDC discovery' "http://localhost:$($script:KeycloakPort)/realms/$($script:KeycloakRealm)/.well-known/openid-configuration" '^200$' 60)) { $failed++ }
    if (-not (Wait-ForHttp 'Swagger UI' "http://localhost:$($script:GatewayPort)/swagger-ui.html" '^(200|302)$' 30)) { $failed++ }
    if (-not (Wait-ForHttp 'RabbitMQ Management UI' "http://localhost:$($script:RabbitMgmtPort)/" '^200$' 30)) { $failed++ }

    # End-to-end auth check with seeded dev candidat account (read-only)
    $accessToken = $null
    try {
        $tokenUri = "http://localhost:$($script:KeycloakPort)/realms/$($script:KeycloakRealm)/protocol/openid-connect/token"
        $tokenBody = @{
            grant_type = 'password'
            client_id  = $script:KeycloakClientId
            username   = 'candidat'
            password   = 'dev-only'
            scope      = 'openid profile email'
        }
        $tokenResp = Invoke-RestMethod -Method Post -Uri $tokenUri -Body $tokenBody -ContentType 'application/x-www-form-urlencoded' -TimeoutSec 10
        $accessToken = $tokenResp.access_token
    } catch {}

    if ($accessToken) {
        Write-Host ("  [PASS] {0,-34} (HTTP 200)" -f 'Keycloak dev login (candidat)')
        $meCode = '000'
        try {
            $meResp = Invoke-WebRequest -Uri "http://localhost:$($script:GatewayPort)/api/users/me" -Headers @{ Authorization = "Bearer $accessToken" } -UseBasicParsing -TimeoutSec 10 -ErrorAction Stop
            $meCode = [string][int]$meResp.StatusCode
        } catch {
            if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
                $meCode = [string][int]$_.Exception.Response.StatusCode
            }
        }
        if ($meCode -eq '200') {
            Write-Host ("  [PASS] {0,-34} (HTTP {1})" -f 'Gateway JWT -> /api/users/me', $meCode)
        } else {
            Write-Host ("  [FAIL] {0,-34} (HTTP {1}, expected 200)" -f 'Gateway JWT -> /api/users/me', $meCode)
            $failed++
        }
    } else {
        Write-Host ("  [FAIL] {0,-34} (could not get access_token)" -f 'Keycloak dev login (candidat)')
        $failed++
    }

    Write-Host ''
    Write-Host '=== SkillMatch Docker stack URLs ==='
    Write-Host '  Frontend:     http://localhost:4200'
    Write-Host "  API Gateway:  http://localhost:$($script:GatewayPort)"
    Write-Host "  Swagger UI:   http://localhost:$($script:GatewayPort)/swagger-ui.html"
    Write-Host "  Eureka:       http://localhost:$($script:EurekaPort)"
    Write-Host "  Keycloak:     http://localhost:$($script:KeycloakPort)/admin/master/console/ (admin / dev-only)"
    Write-Host "  RabbitMQ UI:  http://localhost:$($script:RabbitMgmtPort)"
    Write-Host "  MySQL host:   127.0.0.1:$($script:MysqlPort)"
    Write-Host ''
    Write-Host '  Smoke test:   .\scripts\windows\smoke.ps1'
    Write-Host '  Logs:         docker compose logs -f'
    Write-Host '  Stop all:     docker compose down'
    Write-Host ''

    if ($failed -gt 0) {
        throw "$failed verification check(s) failed."
    }
    Write-Host '[OK] All SkillMatch services are up and verified.'
}

Test-Prerequisites
Initialize-Ports
Build-Images
Ensure-PostgresDatabases
Start-Stack
Verify-Stack

if ($Logs) {
    & docker compose logs -f
}
