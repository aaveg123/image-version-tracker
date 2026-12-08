#!/usr/bin/env bash
# Source from a Bash process with set -euo pipefail (run-local.sh or CI).
# Do not use this with untrusted remote Docker daemons.
prepare_local() {
  local bounds min max low high chosen endpoint port
  for cmd in docker; do
    command -v "$cmd" >/dev/null || { echo "Missing prerequisite: $cmd" >&2; return 1; }
  done
  # Follow the CLI context if explicitly selected; otherwise honor DOCKER_HOST.
  if [[ -n "${DOCKER_CONTEXT:-}" || -z "${DOCKER_HOST:-}" ]]; then
    endpoint=$(env -u DOCKER_API_VERSION docker context inspect "$(env -u DOCKER_API_VERSION docker context show)" --format '{{.Endpoints.docker.Host}}') || return 1
    export DOCKER_HOST="$endpoint"
  fi
  unset DOCKER_CONTEXT
  # This host-local setup cannot reach a remote daemon's loopback database.
  [[ "$DOCKER_HOST" == unix://* ]] || { echo 'Local setup requires a Unix Docker socket (macOS/Linux).' >&2; return 1; }
  env -u DOCKER_API_VERSION docker info >/dev/null || { echo 'Docker unavailable. Start Docker Desktop and run docker info.' >&2; return 1; }
  bounds=$(env -u DOCKER_API_VERSION docker version --format '{{.Server.MinAPIVersion}} {{.Server.APIVersion}}') || return 1
  read -r min max <<< "$bounds"
  [[ "$min" =~ ^1\.([0-9]{1,3})$ ]] || { echo "Invalid minimum Docker API: $min" >&2; return 1; }
  low=$((10#${BASH_REMATCH[1]}))
  [[ "$max" =~ ^1\.([0-9]{1,3})$ ]] || { echo "Invalid maximum Docker API: $max" >&2; return 1; }
  high=$((10#${BASH_REMATCH[1]}))
  (( low <= high )) || { echo 'Invalid Docker API range' >&2; return 1; }
  # Prefer 1.43 rather than unnecessarily using an ancient daemon minimum.
  chosen=43
  if (( chosen > high )); then chosen=$high; fi
  if (( chosen < low )); then chosen=$low; fi
  export TRACKER_DOCKER_API_VERSION="${TRACKER_DOCKER_API_VERSION:-1.$chosen}"
  [[ "$TRACKER_DOCKER_API_VERSION" =~ ^1\.([0-9]{1,3})$ ]] || { echo 'Invalid TRACKER_DOCKER_API_VERSION' >&2; return 1; }
  chosen=$((10#${BASH_REMATCH[1]}))
  (( chosen >= low && chosen <= high )) || { echo "Requested Docker API not in server range ${min}-${max}" >&2; return 1; }
  # Keep CLI negotiation independent of the SDK override (including stale old exports).
  unset DOCKER_API_VERSION
  export DB_PASSWORD="${DB_PASSWORD:-password}"
  export SERVER_PORT="${SERVER_PORT:-8080}"
  if [[ "${TRACKER_EXTERNAL_DB:-0}" == 1 ]]; then
    : "${DB_URL:?Set DB_URL for your external database}"
    export DB_URL DB_USERNAME="${DB_USERNAME:-image_user}"
    echo 'Using explicitly configured external database; Compose skipped.'
  else
    # Never inherit an old JDBC URL or baseline setting for the fresh database.
    export DB_USERNAME=image_user DB_BASELINE_ON_MIGRATE=false
    docker compose up -d --wait --wait-timeout 120 postgres || { echo 'PostgreSQL startup failed. Run docker compose logs postgres.' >&2; return 1; }
    endpoint=$(docker compose port postgres 5432) || return 1
    [[ "$endpoint" =~ ^127\.0\.0\.1:([0-9]{1,5})$ ]] || { echo "Unexpected PostgreSQL port mapping: $endpoint" >&2; return 1; }
    port=$((10#${BASH_REMATCH[1]}))
    (( port > 0 && port <= 65535 )) || return 1
    export DB_URL="jdbc:postgresql://127.0.0.1:$port/image_tracker"
    echo "PostgreSQL: 127.0.0.1:$port (isolated Compose database)"
  fi
  echo "Docker: ${DOCKER_HOST} (SDK API ${TRACKER_DOCKER_API_VERSION}; daemon ${min}-${max})"
  echo "Swagger: http://localhost:$SERVER_PORT/swagger-ui.html"
}
