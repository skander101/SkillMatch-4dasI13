#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-http://localhost:8090}"
EUREKA_URL="${EUREKA_URL:-http://localhost:8761}"
KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8091}"
KEYCLOAK_REALM="${KEYCLOAK_REALM:-skillmatch}"
KEYCLOAK_CLIENT_ID="${KEYCLOAK_CLIENT_ID:-skillmatch-frontend}"
PASS=0
FAIL=0

TMP_BODY="$(mktemp)"
TMP_REG="$(mktemp)"
TMP_HDR="$(mktemp)"
trap 'rm -f "$TMP_BODY" "$TMP_REG" "$TMP_HDR"' EXIT

check() {
  local label="$1"
  local expected_regex="$2"
  shift 2
  local status
  status=$(curl -sS -o "$TMP_BODY" -w "%{http_code}" "$@" || echo "000")
  if [[ "$status" =~ $expected_regex ]]; then
    printf "[PASS] %-42s (HTTP %s)\n" "$label" "$status"
    PASS=$((PASS + 1))
  else
    printf "[FAIL] %-42s (HTTP %s, expected %s)\n" "$label" "$status" "$expected_regex"
    head -c 300 "$TMP_BODY" 2>/dev/null || true
    echo ""
    FAIL=$((FAIL + 1))
  fi
}

echo "=== SkillMatch Smoke Test ==="
echo "Gateway:  $GATEWAY_URL"
echo "Eureka:   $EUREKA_URL"
echo "Keycloak: $KEYCLOAK_URL (realm: $KEYCLOAK_REALM)"

check "Eureka actuator health" "^200$" "$EUREKA_URL/actuator/health"
check "Gateway actuator health" "^200$" "$GATEWAY_URL/actuator/health"
check "Gateway unified Swagger UI" "^(200|302)$" "$GATEWAY_URL/swagger-ui.html"
check "Keycloak OIDC discovery" "^200$" "$KEYCLOAK_URL/realms/$KEYCLOAK_REALM/.well-known/openid-configuration"

TS=$(date +%s)
EMAIL="smoke-${TS}@skillmatch.test"
PASSWD="SmokePass123!"

REG_STATUS=$(curl -sS -o "$TMP_REG" -w "%{http_code}" \
  -X POST "$GATEWAY_URL/api/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"nom\":\"Smoke Test\",\"email\":\"$EMAIL\",\"password\":\"$PASSWD\",\"role\":\"CANDIDAT\"}" || echo "000")

if [[ "$REG_STATUS" =~ ^(200|201)$ ]]; then
  printf "[PASS] %-42s (HTTP %s)\n" "Register smoke user" "$REG_STATUS"
  PASS=$((PASS + 1))
else
  printf "[FAIL] %-42s (HTTP %s)\n" "Register smoke user" "$REG_STATUS"
  head -c 300 "$TMP_REG" 2>/dev/null || true
  echo ""
  FAIL=$((FAIL + 1))
fi

TOKEN_BODY=$(curl -sS -X POST "$KEYCLOAK_URL/realms/$KEYCLOAK_REALM/protocol/openid-connect/token" \
  -d "grant_type=password" \
  -d "client_id=$KEYCLOAK_CLIENT_ID" \
  -d "username=$EMAIL" \
  -d "password=$PASSWD" \
  -d "scope=openid profile email" || echo "{}")

TOKEN=$(printf '%s' "$TOKEN_BODY" | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')
if [[ -n "$TOKEN" ]]; then
  printf "[PASS] %-42s\n" "Keycloak login & extract JWT"
  PASS=$((PASS + 1))
else
  printf "[FAIL] %-42s\n" "Keycloak login & extract JWT"
  FAIL=$((FAIL + 1))
fi

AUTH_HEADER="Authorization: Bearer ${TOKEN:-invalid}"

check "commun: GET /api/users/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/users/me"
check "alertes: GET /api/notifications" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/notifications"
check "offres: GET /api/offers" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/offers"
check "profils: GET /api/profiles/me" "^(200|404)$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/profiles/me"
check "entreprises: GET /api/companies" "^200$" "$GATEWAY_URL/api/companies"
check "tests: GET /api/tests" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/tests"
check "alertes: GET /api/alerts/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/alerts/me"
check "alertes: GET /api/favorites/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/favorites/me"
check "messagerie: GET /api/conversations/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/conversations/me"

PROBLEM_CT=$(curl -sS -D "$TMP_HDR" -o /dev/null -w "%{http_code}" \
  -H "$AUTH_HEADER" "$GATEWAY_URL/api/offers/999999" || echo "000")
if [[ "$PROBLEM_CT" == "404" ]] && grep -qi "application/problem+json" "$TMP_HDR"; then
  printf "[PASS] %-42s (HTTP 404, problem+json)\n" "RFC 7807 ProblemDetail 404"
  PASS=$((PASS + 1))
else
  printf "[FAIL] %-42s (HTTP %s)\n" "RFC 7807 ProblemDetail 404" "$PROBLEM_CT"
  FAIL=$((FAIL + 1))
fi

echo "=== Summary: $PASS passed, $FAIL failed ==="
[[ "$FAIL" -eq 0 ]]
