#!/usr/bin/env bash
set -euo pipefail

GATEWAY_URL="${GATEWAY_URL:-http://localhost:10080}"
EUREKA_URL="${EUREKA_URL:-http://localhost:8761}"
PASS=0
FAIL=0

check() {
  local label="$1"
  local expected_regex="$2"
  shift 2
  local status
  status=$(curl -sS -o /tmp/skillmatch_smoke_body -w "%{http_code}" "$@" || echo "000")
  if [[ "$status" =~ $expected_regex ]]; then
    printf "[PASS] %-42s (HTTP %s)\n" "$label" "$status"
    PASS=$((PASS + 1))
  else
    printf "[FAIL] %-42s (HTTP %s, expected %s)\n" "$label" "$status" "$expected_regex"
    head -c 300 /tmp/skillmatch_smoke_body 2>/dev/null || true
    echo ""
    FAIL=$((FAIL + 1))
  fi
}

echo "=== SkillMatch Smoke Test ==="
echo "Gateway: $GATEWAY_URL"
echo "Eureka:  $EUREKA_URL"

check "Eureka actuator health" "^200$" "$EUREKA_URL/actuator/health"
check "Gateway actuator health" "^200$" "$GATEWAY_URL/actuator/health"
check "Gateway unified Swagger UI" "^(200|302)$" "$GATEWAY_URL/swagger-ui.html"

TS=$(date +%s)
EMAIL="smoke-${TS}@skillmatch.test"
PASSWD="SmokePass123!"

REG_STATUS=$(curl -sS -o /tmp/skillmatch_smoke_reg -w "%{http_code}" \
  -X POST "$GATEWAY_URL/api/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"nom\":\"Smoke\",\"prenom\":\"Test\",\"email\":\"$EMAIL\",\"motDePasse\":\"$PASSWD\",\"role\":\"CANDIDAT\"}" || echo "000")

if [[ "$REG_STATUS" =~ ^(200|201)$ ]]; then
  printf "[PASS] %-42s (HTTP %s)\n" "Register smoke user" "$REG_STATUS"
  PASS=$((PASS + 1))
else
  printf "[FAIL] %-42s (HTTP %s)\n" "Register smoke user" "$REG_STATUS"
  FAIL=$((FAIL + 1))
fi

LOGIN_BODY=$(curl -sS -X POST "$GATEWAY_URL/api/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$EMAIL\",\"motDePasse\":\"$PASSWD\"}" || echo "{}")

TOKEN=$(printf '%s' "$LOGIN_BODY" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
if [[ -n "$TOKEN" ]]; then
  printf "[PASS] %-42s\n" "Login & extract JWT"
  PASS=$((PASS + 1))
else
  printf "[FAIL] %-42s\n" "Login & extract JWT"
  FAIL=$((FAIL + 1))
fi

AUTH_HEADER="Authorization: Bearer ${TOKEN:-invalid}"

check "commun: GET /api/users/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/users/me"
check "commun: GET /api/notifications" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/notifications"
check "offres: GET /api/offers" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/offers"
check "profils: GET /api/profiles/me" "^(200|404)$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/profiles/me"
check "entreprises: GET /api/companies" "^200$" "$GATEWAY_URL/api/companies"
check "tests: GET /api/tests" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/tests"
check "alertes: GET /api/alerts/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/alerts/me"
check "alertes: GET /api/favorites/me" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/favorites/me"
check "messagerie: GET /api/conversations" "^200$" -H "$AUTH_HEADER" "$GATEWAY_URL/api/conversations"

PROBLEM_CT=$(curl -sS -D /tmp/skillmatch_smoke_hdr -o /dev/null -w "%{http_code}" \
  -H "$AUTH_HEADER" "$GATEWAY_URL/api/offers/999999" || echo "000")
if [[ "$PROBLEM_CT" == "404" ]] && grep -qi "application/problem+json" /tmp/skillmatch_smoke_hdr; then
  printf "[PASS] %-42s (HTTP 404, problem+json)\n" "RFC 7807 ProblemDetail 404"
  PASS=$((PASS + 1))
else
  printf "[FAIL] %-42s (HTTP %s)\n" "RFC 7807 ProblemDetail 404" "$PROBLEM_CT"
  FAIL=$((FAIL + 1))
fi

rm -f /tmp/skillmatch_smoke_body /tmp/skillmatch_smoke_reg /tmp/skillmatch_smoke_hdr

echo "=== Summary: $PASS passed, $FAIL failed ==="
[[ "$FAIL" -eq 0 ]]
