# Image Version Tracker

A Java 21 / Spring Boot REST service that captures Docker image metadata and records which immutable image version a caller reports deploying to a service and environment.

> **Scope:** this application tracks image metadata and deployment events. It does not itself deploy containers or independently prove that a deployment is running. A CI/CD job reports a deployment result to this API. Runtime verification can be added through a Kubernetes or container-platform integration.

> **Verification status:** see [verification report](docs/VERIFICATION.md). A green CI run is required before calling this release end-to-end verified.

## Why this problem matters

Container tags such as `latest` are mutable references. The same tag can point to different image content at different times. This service records the image ID and repository digest observed by Docker so deployment history can refer to a specific image version rather than relying only on a mutable tag.

## Features

- Pull and inspect Docker images through Docker Engine using docker-java.
- Capture image name, tag, image ID, repository digest, OCI revision label and image creation timestamp.
- Match repository digests to the requested repository; use the local image ID if a tag resolves to no unambiguous digest. Digest-pinned requests must match the requested digest.
- Persist image captures and deployment events in PostgreSQL.
- Model deployments as many-to-one references to image-version records.
- Query image and deployment history with pagination and filters.
- Validate incoming request payloads and return consistent HTTP error responses.
- Use Flyway for versioned schema creation and Springdoc for interactive API documentation.
- Run Maven verification, real HTTP/Docker/PostgreSQL smoke checks, restart persistence checks, and a container build in GitHub Actions.

## Architecture

```text
Client / CI pipeline
        |
        v
Spring Boot REST Controllers
        |
        v
Application Services -------- Docker SDK -------- Docker Engine / Registry
        |
        v
Spring Data JPA
        |
        v
PostgreSQL
```

### Data model

- `image_versions`: one row per image metadata capture.
- `deployments`: one row per deployment event. `image_version_id` references the captured image version.
- Relationship: one image version can be referenced by many deployment events.

A deployment's image reference is required by the service when creating new records. The database column remains nullable in the compatibility migration so older records from earlier project iterations can still be read and repaired without destructive cleanup.

## Technology stack

- Java 21
- Spring Boot 3.5
- Spring Web, Validation, Spring Data JPA, Actuator
- PostgreSQL 17
- Flyway
- Docker Java SDK 3.4.1
- Maven
- JUnit 5 and Mockito
- Springdoc OpenAPI
- GitHub Actions

## Start from scratch on macOS or Linux

### Prerequisites

- JDK 21 (`java -version`)
- Maven 3.9+ (`mvn -version`)
- Docker Desktop or Docker Engine with Compose v2 (`docker info`, `docker compose version`)
- Python 3 (`python3 --version`) for smoke tests
- Internet access for Maven dependencies and container image pulls

On macOS, install missing tools using Homebrew, for example `brew install openjdk@21 maven python`, and install/open Docker Desktop separately. Ensure Maven uses JDK 21.

### 1. Extract into a new directory

Do not overwrite or delete your older project. This edition uses a separate Compose project (`image-tracker-fresh`) and volume (`tracker_fresh_data`). The old database and containers are not reused or removed. PostgreSQL receives an available loopback host port in the range 55432–55532, so a previous database listening on 5432 does not interfere. The startup script discovers the actual port and configures JDBC automatically.

### 2. Build and launch

From the extracted directory containing `pom.xml`:

```bash
java -version
mvn -version
docker info
mvn clean verify
bash scripts/run-local.sh
```

Keep the last command running. The script waits for PostgreSQL, resolves the current Docker socket, selects an API version within the server's supported range (preferring 1.43), and starts Spring Boot. It does not install software or remove data. If the app port is occupied, use `SERVER_PORT=8081 bash scripts/run-local.sh` instead.

### 3. Verify in a second terminal

```bash
curl -fsS http://localhost:8080/actuator/health
curl -fsS http://localhost:8080/api/docker/health
python3 scripts/smoke_test.py
```

Expected application health: `UP`. Expected Docker health: `CONNECTED`. The smoke suite must exit successfully. Use `TRACKER_URL=http://127.0.0.1:8081 python3 scripts/smoke_test.py` if you changed the HTTP port. Test records are appended to the fresh database.

Open Swagger at http://localhost:8080/swagger-ui.html or use the examples below. OpenAPI JSON is at http://localhost:8080/v3/api-docs.

### 4. Stop and restart

Press Ctrl+C in the Spring Boot terminal. To stop the database while retaining its data:

```bash
docker compose stop postgres
```

Run `bash scripts/run-local.sh` again to restart both. Do not use `docker compose down -v` unless you deliberately want to delete this edition's database. There is no need to stop the older PostgreSQL container.

## Configuration

| Environment variable | Default | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP port |
| `DB_PORT_RANGE` | `55432-55532` | Available host port range for PostgreSQL; accepts one explicit port too |
| `DB_PASSWORD` | `password` (local only) | Shared Compose/Spring password |
| `DOCKER_HOST` | Active context when unset | Local Docker socket |
| `DOCKER_CONTEXT` | CLI default | Explicit context takes priority over DOCKER_HOST |
| `TRACKER_DOCKER_API_VERSION` | Selected within daemon range | SDK API override, independent of CLI negotiation |
| `TRACKER_EXTERNAL_DB` | `0` | Set to 1 to skip Compose and deliberately use a custom JDBC URL |
| `DB_URL` | Discovered by startup script | Required when using external DB; direct Maven runs need explicit URL if not on 5432 |
| `DB_USERNAME` | `image_user` | External database username |
| `DB_BASELINE_ON_MIGRATE` | `false` | Opt-in for known existing external database; never needed for fresh setup |
| `SERVER_ADDRESS` | `127.0.0.1` | HTTP bind address |

Export custom settings in the shell, not by executing `.env.example`. For fresh setup, the startup script replaces any inherited DB_URL, DB_USERNAME and baseline setting with its own isolated database configuration. Explicitly set TRACKER_EXTERNAL_DB=1 to use an existing database, and back it up first. A changed password will not update credentials in an existing volume. The direct `mvn spring-boot:run` command does not perform this setup; use the script.

The application runs on the host to access the local Docker socket. Compose intentionally starts only PostgreSQL. The Dockerfile packages the Java application but is not an all-in-one deployment; containerized runtime Docker access requires a deliberately configured socket, networking and permissions. See [troubleshooting](docs/TROUBLESHOOTING.md).

## API reference and examples

### 1. Capture an image version

```bash
curl -i -X POST http://localhost:8080/api/images/log \
  -H 'Content-Type: application/json' \
  -d '{"imageName":"ubuntu:latest"}'
```

The response contains the database `id`. Use that ID as `imageVersionId` when recording a deployment.

References may be repository names, tagged names or SHA-256 digest-pinned names. Registry ports are supported; the parser intentionally excludes IPv6 registry literals and non-SHA-256 digests. A tag plus digest uses the digest for inspection and retains the supplied tag as metadata.

### 2. List image versions

```bash
curl 'http://localhost:8080/api/images?page=0&size=10&sort=timestamp,desc'
```

### 3. Search image versions

```bash
curl 'http://localhost:8080/api/images/search?name=ubuntu&page=0&size=10'
```

### 4. Fetch one image version

```bash
curl http://localhost:8080/api/images/1
```

### 5. Record a deployment event

```bash
curl -i -X POST http://localhost:8080/api/deployments \
  -H 'Content-Type: application/json' \
  -d '{
    "deploymentId":"deploy-001",
    "serviceName":"catalog-service",
    "environment":"staging",
    "imageVersionId":1,
    "status":"SUCCESS"
  }'
```

Allowed statuses: `SUCCESS`, `FAILED`, `ROLLED_BACK`. Deployment IDs must be unique.

### 6. Query deployment history

```bash
curl 'http://localhost:8080/api/deployments?page=0&size=10'
curl 'http://localhost:8080/api/deployments/service?name=catalog-service&page=0&size=10'
curl 'http://localhost:8080/api/deployments/environment?name=staging&page=0&size=10'
curl 'http://localhost:8080/api/deployments/image-version/1?page=0&size=10'
```

### HTTP status conventions

- `201 Created`: image capture or deployment event created.
- `200 OK`: query completed.
- `400 Bad Request`: invalid input.
- `404 Not Found`: database record missing or Docker returns a typed not-found error. Some registry stream failures may instead return 502.
- `409 Conflict`: duplicate deployment ID or database uniqueness conflict.
- `502 Bad Gateway`: Docker daemon or registry operation failed.
- `503 Service Unavailable`: Docker connectivity health check failed.

## Database migrations and existing databases

Flyway owns schema changes; Hibernate runs with `ddl-auto=validate` and does not silently mutate the schema.

Migrations V1 and V2 are preserved unchanged for existing Flyway checksums. V3 widens the revision label column to TEXT to avoid truncation. The first migration uses idempotent DDL to accommodate the earlier local schema from this project. It adds `image_version_id` without deleting old deployment columns or rows. Legacy deployment records with a null image reference remain visible in history with null image metadata. To repair them, identify the correct `image_versions.id` and update the reference explicitly:

```sql
SELECT id, deployment_id, image_version_id
FROM deployments
WHERE image_version_id IS NULL;

-- Only after identifying the correct image version for a particular row:
-- UPDATE deployments SET image_version_id = <image_versions.id> WHERE id = <deployment row id>;
```

Do not guess mappings or delete historical records just to satisfy a constraint.

## Testing

```bash
mvn clean test
mvn clean verify
```

Tests cover deployment creation, duplicate IDs, unknown image versions, legacy null references, Docker input validation, digest selection, failed pulls, Docker health, and image persistence service behavior. Unit tests mock Docker and repositories; they do not demonstrate real integration. The dependency-free parser checks use only Java 21; the simulated startup checks use Python 3:

```bash
bash scripts/check-core.sh
python3 scripts/checks/check_startup.py
```

With the application running and Docker connected, run the real API smoke suite (requires Python 3; creates two image captures and one deployment in the configured database):

```bash
python3 scripts/smoke_test.py
```

GitHub Actions runs the suite against a fresh PostgreSQL container and real Docker daemon, checks persistence after restarting the app, verifies a populated pre-Flyway database migration, and builds the Dockerfile. The CI job is a release gate, not a claim that the workflow has already passed. See [verification report](docs/VERIFICATION.md) for executed versus pending checks.

## Security and operational considerations

- Docker daemon access is highly privileged. Keep this API on a trusted network and do not expose it publicly without authentication and authorization.
- The Docker health endpoint reveals connectivity status only; it does not expose daemon details.
- Image pulls are synchronous, with a five-minute default callback wait and a 60-second transport response timeout; network stalls can fail sooner. A production-grade version should move pulls to a background job and expose operation status.
- Private registry authentication is not verified; credential helpers may require additional integration.
- For multi-platform images, a repository digest may identify a manifest list/index rather than the platform-specific image manifest. A mutable tag can also be changed by another actor between pull and inspect; use digest-pinned requests for precise identification. OCI revision labels are caller/publisher metadata, not independently verified commit provenance.
- Add authenticated CI identities, audit actor information, rate limits, retention policies and runtime verification before production deployment.

## Roadmap

1. Add isolated repository integration tests using Testcontainers (in addition to the CI smoke suite).
2. Add authentication and role-based access for CI clients.
3. Add idempotency keys and audit actor identity.
4. Move image pulls to asynchronous jobs.
5. Integrate a CI/CD webhook and verify rollout state through Kubernetes.
6. Extend Actuator metrics with business metrics and operational dashboards.

## Publish to GitHub

After the build and smoke suite pass, create an empty repository named `image-version-tracker` on GitHub. From this directory:

```bash
git init -b main
git add .
git status
git commit -m "Initial release of Image Version Tracker"
git remote add origin https://github.com/YOUR_USERNAME/image-version-tracker.git
git push -u origin main
```

Replace YOUR_USERNAME with your GitHub username. If a remote already exists, inspect it with `git remote -v` rather than blindly replacing it. Open the Actions tab and check the Java CI run. Never commit `.env`, logs, credentials or build output. A passing CI run is necessary for an end-to-end verification claim. The project is a local educational backend, not a hardened public service.

## License

MIT. See [LICENSE](LICENSE).
