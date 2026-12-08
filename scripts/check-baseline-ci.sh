#!/usr/bin/env bash
# CI-only: creates a separate database inside the disposable Compose PostgreSQL instance.
set -euo pipefail
cd "$(dirname "$0")/.."
psql_ci() { docker compose exec -T postgres psql -v ON_ERROR_STOP=1 -U image_user "$@"; }
psql_ci -d image_tracker -c 'CREATE DATABASE tracker_legacy;'
# Build a known pre-Flyway schema and seed historical data, without schema history.
psql_ci -d tracker_legacy < src/main/resources/db/migration/V1__create_image_and_deployment_tables.sql
psql_ci -d tracker_legacy <<'SQL'
INSERT INTO image_versions (image_name, tag, image_id) VALUES ('legacy-fixture', 'v1', 'sha256:legacy');
INSERT INTO deployments (deployment_id, service_name, environment, status) VALUES ('legacy-event', 'legacy-service', 'test', 'SUCCESS');
SQL
port_mapping=$(docker compose port postgres 5432)
export DB_URL="jdbc:postgresql://$port_mapping/tracker_legacy"
export DB_BASELINE_ON_MIGRATE=true
export SERVER_PORT=8081
java -jar target/image-version-tracker-1.0.0.jar > /tmp/tracker-legacy.log 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
TRACKER_URL=http://127.0.0.1:8081 python3 - <<'PY'
import sys, time
from urllib.error import URLError
sys.path.insert(0,'scripts')
from smoke_test import call, require
for attempt in range(60):
    try:
        require(call('/actuator/health')['status']=='UP','Legacy app not ready')
        break
    except (URLError,OSError,AssertionError):
        if attempt==59: raise
        time.sleep(2)
require(call('/api/images/search?name=legacy-fixture')['content'][0]['imageName']=='legacy-fixture','Lost legacy image')
row=call('/api/deployments/service?name=legacy-service')['content'][0]
require(row['deploymentId']=='legacy-event' and row['imageVersionId'] is None,'Lost legacy deployment')
print('PASS: baseline migration retains existing image and deployment')
PY
count=$(psql_ci -d tracker_legacy -Atc "SELECT COUNT(*) FROM flyway_schema_history WHERE success AND version IN ('0','1','2','3');")
[[ "$count" == 4 ]] || { echo "Expected baseline and three migrations, got $count" >&2; exit 1; }
echo 'PASS: Flyway baseline 0 and V1-V3 recorded'
