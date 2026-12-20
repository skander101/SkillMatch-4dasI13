<#
.SYNOPSIS
  End-to-end smoke test for the running SkillMatch stack on Windows.
#>
[CmdletBinding()]
param(
    [string]$GatewayUrl = $(if ($env:GATEWAY_URL) { $env:GATEWAY_URL } else { 'http://localhost:8090' }),
    [string]$EurekaUrl = $(if ($env:EUREKA_URL) { $env:EUREKA_URL } else { 'http://localhost:8761' }),
    [string]$KeycloakUrl = $(if ($env:KEYCLOAK_URL) { $env:KEYCLOAK_URL } else { 'http://localhost:8091' }),
    [string]$KeycloakRealm = $(if ($env:KEYCLOAK_REALM) { $env:KEYCLOAK_REALM } else { 'skillmatch' }),
    [string]$KeycloakClientId = $(if ($env:KEYCLOAK_CLIENT_ID) { $env:KEYCLOAK_CLIENT_ID } else { 'skillmatch-frontend' })
)

$ErrorActionPreference = 'Continue'
$script:Pass = 0
$script:Fail = 0

function Invoke-Check {
    param(
        [string]$Label,
        [string]$ExpectedRegex,
        [string]$Url,
        [hashtable]$Headers = @{}
    )
    $code = '000'
    $body = ''
    try {
        $resp = Invoke-WebRequest -Uri $Url -Headers $Headers -UseBasicParsing -MaximumRedirection 0 -TimeoutSec 10 -ErrorAction Stop
        $code = [string][int]$resp.StatusCode
    } catch {
        if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
            $code = [string][int]$_.Exception.Response.StatusCode
            try {
                $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
                $body = $reader.ReadToEnd()
                $reader.Close()
            } catch {}
        }
    }
    if ($code -match $ExpectedRegex) {
        Write-Host ("[PASS] {0,-42} (HTTP {1})" -f $Label, $code)
        $script:Pass++
    } else {
        Write-Host ("[FAIL] {0,-42} (HTTP {1}, expected {2})" -f $Label, $code, $ExpectedRegex)
        if ($body) {
            Write-Host ($body.Substring(0, [Math]::Min(300, $body.Length)))
        }
        $script:Fail++
    }
}

Write-Host '=== SkillMatch Smoke Test ==='
Write-Host "Gateway:  $GatewayUrl"
Write-Host "Eureka:   $EurekaUrl"
Write-Host "Keycloak: $KeycloakUrl (realm: $KeycloakRealm)"

Invoke-Check 'Eureka actuator health' '^200$' "$EurekaUrl/actuator/health"
Invoke-Check 'Gateway actuator health' '^200$' "$GatewayUrl/actuator/health"
Invoke-Check 'Gateway unified Swagger UI' '^(200|302)$' "$GatewayUrl/swagger-ui.html"
Invoke-Check 'Keycloak OIDC discovery' '^200$' "$KeycloakUrl/realms/$KeycloakRealm/.well-known/openid-configuration"

$ts = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$email = "smoke-$ts@skillmatch.test"
$passwd = 'SmokePass123!'

$regCode = '000'
try {
    $regPayload = @{
        nom      = 'Smoke Test'
        email    = $email
        password = $passwd
        role     = 'CANDIDAT'
    } | ConvertTo-Json
    $regResp = Invoke-WebRequest -Method Post -Uri "$GatewayUrl/api/auth/register" `
        -ContentType 'application/json' -Body $regPayload -UseBasicParsing -TimeoutSec 15 -ErrorAction Stop
    $regCode = [string][int]$regResp.StatusCode
} catch {
    if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
        $regCode = [string][int]$_.Exception.Response.StatusCode
    }
}

if ($regCode -match '^(200|201)$') {
    Write-Host ("[PASS] {0,-42} (HTTP {1})" -f 'Register smoke user', $regCode)
    $script:Pass++
} else {
    Write-Host ("[FAIL] {0,-42} (HTTP {1})" -f 'Register smoke user', $regCode)
    $script:Fail++
}

$token = $null
try {
    $tokenBody = @{
        grant_type = 'password'
        client_id  = $KeycloakClientId
        username   = $email
        password   = $passwd
        scope      = 'openid profile email'
    }
    $tokenResp = Invoke-RestMethod -Method Post -Uri "$KeycloakUrl/realms/$KeycloakRealm/protocol/openid-connect/token" `
        -Body $tokenBody -ContentType 'application/x-www-form-urlencoded' -TimeoutSec 10
    $token = $tokenResp.access_token
} catch {}

if ($token) {
    Write-Host ("[PASS] {0,-42}" -f 'Keycloak login & extract JWT')
    $script:Pass++
} else {
    Write-Host ("[FAIL] {0,-42}" -f 'Keycloak login & extract JWT')
    $script:Fail++
}

$authHeaders = @{ Authorization = "Bearer $(if ($token) { $token } else { 'invalid' })" }

Invoke-Check 'commun: GET /api/users/me' '^200$' "$GatewayUrl/api/users/me" $authHeaders
Invoke-Check 'alertes: GET /api/notifications' '^200$' "$GatewayUrl/api/notifications" $authHeaders
Invoke-Check 'offres: GET /api/offers' '^200$' "$GatewayUrl/api/offers" $authHeaders
Invoke-Check 'profils: GET /api/profiles/me' '^(200|404)$' "$GatewayUrl/api/profiles/me" $authHeaders
Invoke-Check 'entreprises: GET /api/companies' '^200$' "$GatewayUrl/api/companies"
Invoke-Check 'tests: GET /api/tests' '^200$' "$GatewayUrl/api/tests" $authHeaders
Invoke-Check 'alertes: GET /api/alerts/me' '^200$' "$GatewayUrl/api/alerts/me" $authHeaders
Invoke-Check 'alertes: GET /api/favorites/me' '^200$' "$GatewayUrl/api/favorites/me" $authHeaders
Invoke-Check 'messagerie: GET /api/conversations/me' '^200$' "$GatewayUrl/api/conversations/me" $authHeaders

$problemCode = '000'
$contentType = ''
try {
    $pResp = Invoke-WebRequest -Uri "$GatewayUrl/api/offers/999999" -Headers $authHeaders -UseBasicParsing -TimeoutSec 10 -ErrorAction Stop
    $problemCode = [string][int]$pResp.StatusCode
    $contentType = [string]$pResp.Headers['Content-Type']
} catch {
    if ($_.Exception.Response) {
        $problemCode = [string][int]$_.Exception.Response.StatusCode
        $contentType = [string]$_.Exception.Response.ContentType
    }
}

if ($problemCode -eq '404' -and $contentType -match 'application/problem\+json') {
    Write-Host ("[PASS] {0,-42} (HTTP 404, problem+json)" -f 'RFC 7807 ProblemDetail 404')
    $script:Pass++
} else {
    Write-Host ("[FAIL] {0,-42} (HTTP {1}, Content-Type: {2})" -f 'RFC 7807 ProblemDetail 404', $problemCode, $contentType)
    $script:Fail++
}

Write-Host "=== Summary: $($script:Pass) passed, $($script:Fail) failed ==="
if ($script:Fail -gt 0) { exit 1 }
