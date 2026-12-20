#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
RUN_DIR="$ROOT_DIR/.run"

if [[ ! -d "$RUN_DIR" ]]; then
  echo "No .run directory found; nothing to stop."
  exit 0
fi

shopt -s nullglob
PID_FILES=("$RUN_DIR"/*.pid)

if [[ ${#PID_FILES[@]} -eq 0 ]]; then
  echo "No running PID files found."
  exit 0
fi

for pid_file in "${PID_FILES[@]}"; do
  name="$(basename "$pid_file" .pid)"
  pid="$(cat "$pid_file" 2>/dev/null || true)"
  if [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null; then
    echo "[STOP] $name (PID $pid)"
    # Kill process group/children if possible, then the process itself
    pkill -TERM -P "$pid" 2>/dev/null || true
    kill -TERM "$pid" 2>/dev/null || true
  fi
done

sleep 2

for pid_file in "${PID_FILES[@]}"; do
  name="$(basename "$pid_file" .pid)"
  pid="$(cat "$pid_file" 2>/dev/null || true)"
  if [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null; then
    echo "[KILL] $name (PID $pid)"
    pkill -KILL -P "$pid" 2>/dev/null || true
    kill -KILL "$pid" 2>/dev/null || true
  fi
  rm -f "$pid_file"
done

echo "All SkillMatch processes stopped."
