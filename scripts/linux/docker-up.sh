#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT_DIR"

BUILD=true
BUILD_MODE="auto"   # auto | local | docker
FOLLOW_LOGS=false
SKIP_VERIFY=false

BACKEND_SERVICES=(
  "discovery-service:8761"
  "commun-service:8087"
  "offres-service:8081"
  "profils-service:8082"
  "entreprises-service:8083"
  "tests-service:8084"
  "alertes-service:8085"
  "messagerie-service:8086"
  "api-gateway:8090"
)

POSTGRES_DBS=("offres_db" "entreprises_db" "alertes_db" "keycloak_db")

usage() {
  cat <<'EOF'
Usage: ./scripts/linux/docker-up.sh [options]

Builds (if needed), starts, and verifies the entire SkillMatch Docker Compose stack.

Options:
  --no-build             Skip building images (use existing local images)
  --build-mode <mode>    Build strategy: auto (default), local, or docker
                           auto   - uses local Maven JAR build if mvn is installed, else sequential docker compose build
                           local  - builds JARs via local Maven (reuses ~/.m2 cache) and packages into eclipse-temurin:17-jre
                           docker - builds each backend service sequentially via docker compose build
  --skip-verify          Skip post-startup endpoint and auth verification
  --logs, -f             Follow container logs after startup and verification
  --help, -h             Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --no-build)
      BUILD=false
      ;;
    --build-mode)
      if [[ $# -lt 2 ]]; then
        echo "[ERROR] --build-mode requires one of: auto, local, docker" >&2
        exit 1
      fi
      BUILD_MODE="$2"
      shift
      ;;
    --build-mode=*)
      BUILD_MODE="${1#*=}"
      ;;
    --skip-verify)
      SKIP_VERIFY=true
      ;;
    --logs|-f)
      FOLLOW_LOGS=true
      ;;
    --help|-h)
      usage
      exit 0
      ;;
    *)
      echo "[ERROR] Unknown option: $1" >&2
      usage >&2
      exit 1
      ;;
  esac
  shift
done

if [[ "$BUILD_MODE" != "auto" && "$BUILD_MODE" != "local" && "$BUILD_MODE" != "docker" ]]; then
  echo "[ERROR] Invalid --build-mode: $BUILD_MODE (expected auto, local, or docker)" >&2
  exit 1
fi

read_env_var() {
  local key="$1"
  local default="$2"
  local val=""
  if [[ -f "$ROOT_DIR/.env" ]]; then
    val="$(grep -E "^${key}=" "$ROOT_DIR/.env" | tail -n 1 | cut -d= -f2- | tr -d '\r' || true)"
  fi
  echo "${val:-$default}"
}

is_port_in_use() {
  local port="$1"
  if command -v ss >/dev/null 2>&1; then
    ss -tlnH 2>/dev/null | awk '{print $4}' | grep -qE "(^|:)${port}$"
  elif command -v lsof >/dev/null 2>&1; then
    lsof -iTCP:"$port" -sTCP:LISTEN -t >/dev/null 2>&1
  else
    (echo >/dev/tcp/127.0.0.1/"$port") >/dev/null 2>&1
  fi
}

container_owns_port() {
  local service="$1"
  local port="$2"
  local mapped
  mapped="$(docker compose port "$service" 2>/dev/null || true)"
  if [[ -n "$mapped" ]] && echo "$mapped" | grep -qE ":${port}$"; then
    return 0
  fi
  local running_ports
  running_ports="$(docker compose ps --format '{{.Service}} {{.Ports}}' 2>/dev/null || true)"
  echo "$running_ports" | grep -E "^${service} " | grep -qE "[:.]${port}->"
}

check_prerequisites() {
  echo "[1/5] Checking prerequisites..."
  if ! command -v docker >/dev/null 2>&1; then
    echo "[ERROR] docker is not installed or not in PATH." >&2
    exit 1
  fi
  if ! docker compose version >/dev/null 2>&1; then
    echo "[ERROR] Docker Compose v2 plugin ('docker compose') is not available." >&2
    exit 1
  fi
  if ! docker info >/dev/null 2>&1; then
    echo "[ERROR] Docker daemon is not running or not accessible." >&2
    echo "        Try: sudo systemctl start docker" >&2
    exit 1
  fi
  if ! command -v curl >/dev/null 2>&1; then
    echo "[WARN] curl is not installed; endpoint verification may be limited."
  fi

  if [[ ! -f "$ROOT_DIR/.env" ]]; then
    if [[ -f "$ROOT_DIR/.env.example" ]]; then
      echo "[ENV] Creating .env from .env.example..."
      cp "$ROOT_DIR/.env.example" "$ROOT_DIR/.env"
    else
      echo "[WARN] No .env or .env.example found; using docker-compose.yml defaults."
    fi
  fi
}

prepare_ports() {
  MYSQL_PORT="${MYSQL_PORT:-$(read_env_var MYSQL_PORT 3306)}"
  POSTGRES_PORT="${POSTGRES_PORT:-$(read_env_var POSTGRES_PORT 5432)}"
  MONGO_PORT="${MONGO_PORT:-$(read_env_var MONGO_PORT 27017)}"
  RABBITMQ_PORT="${RABBITMQ_PORT:-$(read_env_var RABBITMQ_PORT 5673)}"
  RABBITMQ_MANAGEMENT_PORT="${RABBITMQ_MANAGEMENT_PORT:-$(read_env_var RABBITMQ_MANAGEMENT_PORT 15673)}"
  KEYCLOAK_PORT="${KEYCLOAK_PORT:-$(read_env_var KEYCLOAK_PORT 8091)}"
  EUREKA_PORT="${EUREKA_PORT:-$(read_env_var EUREKA_PORT 8761)}"
  GATEWAY_PORT="${GATEWAY_PORT:-$(read_env_var GATEWAY_PORT 8090)}"
  KEYCLOAK_REALM="$(read_env_var KEYCLOAK_REALM skillmatch)"
  KEYCLOAK_CLIENT_ID="$(read_env_var KEYCLOAK_CLIENT_ID skillmatch-frontend)"
  POSTGRES_USER="$(read_env_var POSTGRES_USER skillmatch)"
  POSTGRES_DB="$(read_env_var POSTGRES_DB postgres)"

  # Auto-avoid host port conflict for MySQL (common when local MySQL/XAMPP runs on 3306)
  if is_port_in_use "$MYSQL_PORT" && ! container_owns_port "mysql" "$MYSQL_PORT"; then
    local candidate=$((MYSQL_PORT + 1))
    while is_port_in_use "$candidate"; do
      candidate=$((candidate + 1))
    done
    echo "[PORT] Host port ${MYSQL_PORT} is already in use (likely local MySQL/XAMPP)."
    echo "       Using MYSQL_PORT=${candidate} for this Docker stack (internal container traffic still uses mysql:3306)."
    export MYSQL_PORT="$candidate"
  fi

  local check_list=(
    "postgres:${POSTGRES_PORT}"
    "mongo:${MONGO_PORT}"
    "rabbitmq:${RABBITMQ_PORT}"
    "rabbitmq:${RABBITMQ_MANAGEMENT_PORT}"
    "keycloak:${KEYCLOAK_PORT}"
    "discovery-service:${EUREKA_PORT}"
    "api-gateway:${GATEWAY_PORT}"
    "frontend:4200"
  )
  local entry svc port
  for entry in "${check_list[@]}"; do
    svc="${entry%%:*}"
    port="${entry##*:}"
    if is_port_in_use "$port" && ! container_owns_port "$svc" "$port"; then
      echo "[WARN] Host port ${port} (for ${svc}) appears to be in use by another process."
    fi
  done
}

build_backend_local() {
  echo "[BUILD] Local Maven mode (reuses ~/.m2/repository across all 9 backend services)..."
  local entry svc port pom jar_dir offline_ok=false

  if [[ -d "$HOME/.m2/repository" ]]; then
    offline_ok=true
  fi

  for entry in "${BACKEND_SERVICES[@]}"; do
    svc="${entry%%:*}"
    port="${entry##*:}"
    pom="Backend/${svc}/pom.xml"
    jar_dir="Backend/${svc}/target"

    echo "  -> Building JAR for ${svc}..."
    if [[ "$offline_ok" == "true" ]]; then
      if ! mvn -o -q -f "$pom" -DskipTests package; then
        echo "     (offline cache incomplete for ${svc}, retrying online...)"
        mvn -q -f "$pom" -DskipTests package
      fi
    else
      mvn -q -f "$pom" -DskipTests package
    fi

    echo "  -> Packaging Docker image skillmatch-${svc}:latest (port ${port})..."
    local jar_file
    jar_file="$(find "$jar_dir" -maxdepth 1 -name '*.jar' ! -name '*.original' | head -n 1)"
    if [[ -z "$jar_file" ]]; then
      echo "[ERROR] No runnable JAR found in ${jar_dir}" >&2
      exit 1
    fi
    local jar_name
    jar_name="$(basename "$jar_file")"

    printf 'FROM eclipse-temurin:17-jre\nRUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*\nWORKDIR /app\nCOPY %s app.jar\nEXPOSE %s\nENTRYPOINT ["java", "-jar", "/app/app.jar"]\n' \
      "$jar_name" "$port" \
      | docker build -t "skillmatch-${svc}:latest" -f - "$jar_dir"
  done
}

build_backend_docker_sequential() {
  echo "[BUILD] Sequential Docker mode (prevents parallel Maven DNS/network collisions)..."
  local entry svc
  for entry in "${BACKEND_SERVICES[@]}"; do
    svc="${entry%%:*}"
    echo "  -> docker compose build ${svc}"
    docker compose build "$svc"
  done
}

build_images() {
  if [[ "$BUILD" == "false" ]]; then
    echo "[2/5] Skipping image build (--no-build)."
    return 0
  fi

  echo "[2/5] Building Docker images (mode: ${BUILD_MODE})..."
  local mode="$BUILD_MODE"
  if [[ "$mode" == "auto" ]]; then
    if command -v mvn >/dev/null 2>&1; then
      mode="local"
    else
      echo "[INFO] Maven (mvn) not found locally; falling back to sequential Docker builds."
      mode="docker"
    fi
  fi

  if [[ "$mode" == "local" ]]; then
    build_backend_local
  else
    build_backend_docker_sequential
  fi

  echo "  -> Building frontend image..."
  docker compose build frontend
}

ensure_postgres_databases() {
  echo "[3/5] Starting core infrastructure and ensuring PostgreSQL databases exist..."
  docker compose up -d --no-build --wait postgres mongo mysql rabbitmq

  local db exists
  for db in "${POSTGRES_DBS[@]}"; do
    exists="$(docker compose exec -T postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -tAc "SELECT 1 FROM pg_database WHERE datname='${db}'" 2>/dev/null | tr -d '[:space:]' || true)"
    if [[ "$exists" != "1" ]]; then
      echo "  -> Creating missing PostgreSQL database: ${db}"
      docker compose exec -T postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "CREATE DATABASE ${db};" >/dev/null
    fi
  done
}

start_stack() {
  echo "[4/5] Starting all SkillMatch containers and waiting for healthchecks..."
  docker compose up -d --no-build --wait
}

wait_for_http() {
  local label="$1"
  local url="$2"
  local expected_regex="$3"
  local max_wait="${4:-60}"
  local elapsed=0
  local code="000"

  while (( elapsed < max_wait )); do
    code="$(curl -s -o /dev/null -w "%{http_code}" --max-time 5 "$url" || echo "000")"
    if [[ "$code" =~ $expected_regex ]]; then
      printf "  [PASS] %-34s (HTTP %s) %s\n" "$label" "$code" "$url"
      return 0
    fi
    sleep 2
    elapsed=$((elapsed + 2))
  done

  printf "  [FAIL] %-34s (HTTP %s, expected %s) %s\n" "$label" "$code" "$expected_regex" "$url"
  return 1
}

verify_stack() {
  if [[ "$SKIP_VERIFY" == "true" ]]; then
    echo "[5/5] Skipping verification (--skip-verify)."
    return 0
  fi

  echo "[5/5] Verifying running containers and endpoints..."
  echo ""
  docker compose ps
  echo ""

  local failed=0

  if command -v curl >/dev/null 2>&1; then
    wait_for_http "Frontend" "http://localhost:4200/" "^200$" 60 || failed=$((failed + 1))
    wait_for_http "API Gateway health" "http://localhost:${GATEWAY_PORT}/actuator/health" "^200$" 60 || failed=$((failed + 1))
    wait_for_http "Eureka health" "http://localhost:${EUREKA_PORT}/actuator/health" "^200$" 60 || failed=$((failed + 1))
    wait_for_http "Keycloak OIDC discovery" "http://localhost:${KEYCLOAK_PORT}/realms/${KEYCLOAK_REALM}/.well-known/openid-configuration" "^200$" 60 || failed=$((failed + 1))
    wait_for_http "Swagger UI" "http://localhost:${GATEWAY_PORT}/swagger-ui.html" "^(200|302)$" 30 || failed=$((failed + 1))
    wait_for_http "RabbitMQ Management UI" "http://localhost:${RABBITMQ_MANAGEMENT_PORT}/" "^200$" 30 || failed=$((failed + 1))

    # End-to-end auth check with seeded dev candidat account (read-only)
    local token_resp access_token
    token_resp="$(curl -s --max-time 10 -X POST \
      "http://localhost:${KEYCLOAK_PORT}/realms/${KEYCLOAK_REALM}/protocol/openid-connect/token" \
      -d "grant_type=password" \
      -d "client_id=${KEYCLOAK_CLIENT_ID}" \
      -d "username=candidat" \
      -d "password=dev-only" \
      -d "scope=openid profile email" || echo "")"
    access_token="$(printf '%s' "$token_resp" | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')"

    if [[ -n "$access_token" ]]; then
      printf "  [PASS] %-34s (HTTP 200)\n" "Keycloak dev login (candidat)"
      local me_code
      me_code="$(curl -s -o /dev/null -w "%{http_code}" --max-time 10 \
        -H "Authorization: Bearer ${access_token}" \
        "http://localhost:${GATEWAY_PORT}/api/users/me" || echo "000")"
      if [[ "$me_code" == "200" ]]; then
        printf "  [PASS] %-34s (HTTP %s)\n" "Gateway JWT -> /api/users/me" "$me_code"
      else
        printf "  [FAIL] %-34s (HTTP %s, expected 200)\n" "Gateway JWT -> /api/users/me" "$me_code"
        failed=$((failed + 1))
      fi
    else
      printf "  [FAIL] %-34s (could not get access_token)\n" "Keycloak dev login (candidat)"
      failed=$((failed + 1))
    fi
  else
    echo "  [WARN] curl unavailable; skipping HTTP verification."
  fi

  echo ""
  echo "=== SkillMatch Docker stack URLs ==="
  echo "  Frontend:     http://localhost:4200"
  echo "  API Gateway:  http://localhost:${GATEWAY_PORT}"
  echo "  Swagger UI:   http://localhost:${GATEWAY_PORT}/swagger-ui.html"
  echo "  Eureka:       http://localhost:${EUREKA_PORT}"
  echo "  Keycloak:     http://localhost:${KEYCLOAK_PORT}/admin/master/console/ (admin / dev-only)"
  echo "  RabbitMQ UI:  http://localhost:${RABBITMQ_MANAGEMENT_PORT}"
  echo "  MySQL host:   127.0.0.1:${MYSQL_PORT}"
  echo ""
  echo "  Smoke test:   ./scripts/linux/smoke.sh"
  echo "  Logs:         docker compose logs -f"
  echo "  Stop all:     docker compose down"
  echo ""

  if (( failed > 0 )); then
    echo "[ERROR] ${failed} verification check(s) failed." >&2
    exit 1
  fi
  echo "[OK] All SkillMatch services are up and verified."
}

check_prerequisites
prepare_ports
build_images
ensure_postgres_databases
start_stack
verify_stack

if [[ "$FOLLOW_LOGS" == "true" ]]; then
  exec docker compose logs -f
fi
