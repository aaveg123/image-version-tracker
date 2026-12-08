# Quick start: fresh installation on macOS

1. Open Docker Desktop. Extract this archive into a new folder; do not overwrite the old project.
2. Open a terminal in the directory containing `pom.xml`. Run these commands (only copy the commands, not terminal output):

```bash
java -version
mvn -version
docker info
mvn clean verify
bash scripts/run-local.sh
```

3. Keep the terminal running. Open http://localhost:8080/swagger-ui.html.
4. In a second terminal in the same directory:

```bash
curl -fsS http://localhost:8080/actuator/health
curl -fsS http://localhost:8080/api/docker/health
python3 scripts/smoke_test.py
```

Expect `UP`, `CONNECTED`, and a passing smoke test. No need to manually create tables, stop the old database, set a baseline flag, or edit ports. Docker Compose selects a PostgreSQL port from 55432–55532; the startup script reads it. Existing old database data is not imported.

If Docker context is stale, run `DOCKER_CONTEXT=desktop-linux bash scripts/run-local.sh`. If 8080 is occupied, run `SERVER_PORT=8081 bash scripts/run-local.sh` and use port 8081 in URLs (including `TRACKER_URL` for the smoke test).

To stop, press Ctrl+C in the first terminal and run `docker compose stop postgres`. Restart with the same startup command. Your fresh database persists.

Read README.md for API examples, GitHub publishing and architecture. See docs/VERIFICATION.md for actual versus pending test results. Do not publish claims of successful runtime tests until they pass locally or on CI.
