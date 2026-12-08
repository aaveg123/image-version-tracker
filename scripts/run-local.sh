#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
for cmd in mvn java; do
  command -v "$cmd" >/dev/null || { echo "Missing prerequisite: $cmd" >&2; exit 1; }
done
source scripts/prepare-local.sh
prepare_local
exec mvn spring-boot:run
