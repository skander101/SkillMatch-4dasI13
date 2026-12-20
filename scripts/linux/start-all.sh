#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../.." && pwd)"
RUN_DIR="$ROOT_DIR/.run"
LOG_DIR="$RUN_DIR/logs"
mkdir -p "$LOG_DIR"

BACKGROUND=false
if [[ "${1:-}" == "--bg" ]]; then
  BACKGROUND=true
fi

# Load .env if present, otherwise fall back to .env.example defaults
if [[ -f "$ROOT_DIR/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env"
  set +a
elif [[ -f "$ROOT_DIR/.env.example" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "$ROOT_DIR/.env.example"
  set +a
fi

# Ensure microservices register and fetch from Eureka when running the full stack
export EUREKA_REGISTER="${EUREKA_REGISTER_FULL:-true}"
export EUREKA_FETCH="${EUREKA_FETCH_FULL:-true}"
export EUREKA_URL="${EUREKA_URL:-http://localhost:8761/eureka/}"
export GATEWAY_PORT="${GATEWAY_PORT:-8090}"
export JWT_SECRET="${JWT_SECRET:-dev-only-skillmatch-jwt-secret-2026-change-me-0123456789abcdef-0123456789}"
export MESSAGING_ENABLED="${MESSAGING_ENABLED:-true}"

MONGO_USER="${MONGO_USER:-skillmatch}"
MONGO_PASSWORD="${MONGO_PASSWORD:-skillmatch}"
MONGO_HOST="${MONGO_HOST:-localhost}"
MONGO_PORT="${MONGO_PORT:-27017}"
MONGO_AUTH_DATABASE="${MONGO_AUTH_DATABASE:-admin}"
MONGO_DATABASE="${MONGO_DATABASE:-commun_notifications}"
export MONGODB_URI="${MONGODB_URI:-mongodb://${MONGO_USER}:${MONGO_PASSWORD}@${MONGO_HOST}:${MONGO_PORT}/${MONGO_DATABASE}?authSource=${MONGO_AUTH_DATABASE}}"
export MESSAGERIE_MONGODB_URI="${MESSAGERIE_MONGODB_URI:-mongodb://${MONGO_USER}:${MONGO_PASSWORD}@${MONGO_HOST}:${MONGO_PORT}/messagerie_db?authSource=${MONGO_AUTH_DATABASE}}"
export TESTS_MONGODB_URI="${TESTS_MONGODB_URI:-mongodb://${MONGO_USER}:${MONGO_PASSWORD}@${MONGO_HOST}:${MONGO_PORT}/tests_db?authSource=${MONGO_AUTH_DATABASE}}"

SERVICES=(
  "commun-service"
  "offres-service"
  "profils-service"
  "entreprises-service"
  "tests-service"
  "alertes-service"
  "messagerie-service"
)

start_process() {
  local name="$1"
  local workdir="$2"
  shift 2
  local log_file="$LOG_DIR/${name}.log"
  local pid_file="$RUN_DIR/${name}.pid"

  if [[ -f "$pid_file" ]] && kill -0 "$(cat "$pid_file")" 2>/dev/null; then
    echo "[SKIP] $name already running (PID $(cat "$pid_file"))"
    return 0
  fi

  echo "[START] $name -> $log_file"
  (
    cd "$workdir"
    exec "$@"
  ) >"$log_file" 2>&1 &
  echo $! >"$pid_file"
}

wait_for_url() {
  local name="$1"
  local url="$2"
  local max_wait="${3:-90}"
  local elapsed=0

  printf "Waiting for %s (%s)" "$name" "$url"
  while ! curl -fsS "$url" >/dev/null 2>&1; do
    if (( elapsed >= max_wait )); then
      echo " TIMEOUT after ${max_wait}s"
      return 1
    fi
    printf "."
    sleep 2
    elapsed=$((elapsed + 2))
  done
  echo " UP"
}

cleanup() {
  echo ""
  echo "Stopping all SkillMatch processes..."
  "$SCRIPT_DIR/stop-all.sh"
}

if [[ "$BACKGROUND" == "false" ]]; then
  trap cleanup INT TERM
fi

# Ensure data stores are healthy before starting services (postgres -> alertes, mongo -> commun)
if command -v docker >/dev/null 2>&1 && docker compose version >/dev/null 2>&1; then
  echo "[INFRA] Starting Postgres, MongoDB and RabbitMQ via docker compose (waiting for health)..."
  if ! (cd "$ROOT_DIR" && docker compose up -d --wait postgres mongo rabbitmq); then
    echo "[WARN] Could not start/verify PostgreSQL, MongoDB or RabbitMQ; continuing anyway."
  fi
fi

# 1. Start Eureka Discovery Server first
start_process "discovery-service" "$ROOT_DIR/Backend/discovery-service" mvn -q spring-boot:run
wait_for_url "discovery-service" "http://localhost:8761/actuator/health" 120

# 2. Start each business microservice as an independent process
for svc in "${SERVICES[@]}"; do
  start_process "$svc" "$ROOT_DIR/Backend/$svc" mvn -q spring-boot:run
done

# 3. Start API Gateway
start_process "api-gateway" "$ROOT_DIR/Backend/api-gateway" mvn -q spring-boot:run

# 4. Start Angular Frontend (ensure Node >= 20 via nvm if system node is older)
if [[ -s "${NVM_DIR:-$HOME/.nvm}/nvm.sh" ]]; then
  # shellcheck disable=SC1091
  source "${NVM_DIR:-$HOME/.nvm}/nvm.sh"
  nvm use 22 >/dev/null 2>&1 || nvm use 20 >/dev/null 2>&1 || true
fi

if [[ ! -d "$ROOT_DIR/Frontend/node_modules" ]]; then
  echo "[FRONTEND] Installing npm dependencies..."
  (cd "$ROOT_DIR/Frontend" && npm install)
fi
start_process "frontend" "$ROOT_DIR/Frontend" npx ng serve --port 4200

echo ""
echo "=== SkillMatch stack launching ==="
echo "  Eureka:     http://localhost:8761"
echo "  Gateway:    http://localhost:${GATEWAY_PORT}"
echo "  Swagger UI: http://localhost:${GATEWAY_PORT}/swagger-ui.html"
echo "  Frontend:   http://localhost:4200"
echo "  Logs:       $LOG_DIR/*.log"
echo "  Stop all:   ./scripts/linux/stop-all.sh"
echo ""

if [[ "$BACKGROUND" == "true" ]]; then
  exit 0
fi

echo "Press Ctrl+C to stop all services..."
wait
