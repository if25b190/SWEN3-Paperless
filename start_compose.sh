#!/usr/bin/env bash
# Start the stack with .env.local as Compose's env file (no .env needed).
# Usage: ./start_compose.sh [-d --build] [extra docker compose up args...]
set -euo pipefail
cd "$(dirname "$0")"
export COMPOSE_ENV_FILES=.env.local
if [ $# -eq 0 ]; then
  set -- up -d --build
else
  set -- up "$@"
fi
exec docker compose "$@"
