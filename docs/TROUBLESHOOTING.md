# Troubleshooting

## PostgreSQL port already in use
The fresh edition automatically uses a free port in 55432–55532 and a separate Compose project/volume. It does not require port 5432. Run `docker compose port postgres 5432` to see the selected port. If the entire range is occupied, run `DB_PORT_RANGE=56000-56100 bash scripts/run-local.sh`. Do not delete old containers or volumes. If a previous fresh-edition container exists, Compose may recreate it when you change the port mapping; the named volume preserves its data.

## Docker disconnected
Open Docker Desktop, then run `docker info`, `docker context ls`, and `docker version`. On macOS use `DOCKER_CONTEXT=desktop-linux bash scripts/run-local.sh` if the shell has an obsolete DOCKER_HOST. The script resolves the local Unix socket and sets a separate SDK API override within the daemon's reported range (prefers 1.43). CLI negotiation remains enabled. Override using `TRACKER_DOCKER_API_VERSION=1.44 bash scripts/run-local.sh` only if supported by your daemon. Check `/api/docker/health` and the application logs for the underlying error. Compatibility is not guaranteed for every Engine version.

## Flyway non-empty schema
Fresh installation does not baseline the database. If you intentionally use a previous database, back it up first. For a known pre-Flyway schema with no history, use `TRACKER_EXTERNAL_DB=1 DB_URL=jdbc:postgresql://127.0.0.1:5432/image_tracker DB_BASELINE_ON_MIGRATE=true bash scripts/run-local.sh` with the correct credentials. Then omit the baseline flag on subsequent runs. Migrations V1–V3 are unchanged; V1 supports the known earlier project schema, not arbitrary databases.

## HTTP port 8080 occupied
Use `SERVER_PORT=8081 bash scripts/run-local.sh`. Use the new port for Swagger and `TRACKER_URL=http://127.0.0.1:8081 python3 scripts/smoke_test.py`.

## Database credentials or startup
Run `docker compose ps`, `docker compose logs postgres`, and `docker compose port postgres 5432`. Use the same DB_PASSWORD on every restart of the same volume. Changing an environment variable does not update an existing database password. Do not delete the volume to resolve a password error.

## Shell errors
Paste only the commands from the README, not terminal output or warning lines. Docker warnings about iptables or seccomp do not by themselves mean the daemon is disconnected.
