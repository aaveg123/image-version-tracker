# Verification — fresh-install edition

## Executed checks

- Java 21 compiled the production `ImageReference` class and the dependency-free check harness; 35 assertions passed.
- 12 mocked startup scenarios passed: context selection, stale API/JDBC/baseline overrides, explicit settings, newer/older daemon API ranges, invalid API response, unavailable Docker, Compose failure, malformed port, out-of-range API override, unsupported remote socket, and explicit external database behavior (including missing URL).
- See the validation log in this folder for syntax and packaging checks.
- V1, V2 and V3 SQL migrations are identical to the reviewed archive to preserve Flyway checksums.

Mocked startup checks do not start Docker or PostgreSQL. This is a fresh packaging of the reviewed Java implementation, not an unrelated rewrite. Changes focus on isolation, port discovery, consistent startup and CI.

## Not executed in the packaging environment

Maven, Docker and PostgreSQL are unavailable; Maven Central DNS resolution failed. Consequently full dependency compilation, JUnit/Mockito execution, real Docker connectivity, database migrations, HTTP smoke tests, restart persistence, and Docker image building have not been run here. A green GitHub Actions result is the verification gate; do not claim these tests already passed.

## Supplied automated verification

- `mvn clean verify`: 15 JUnit test methods (Docker/repositories mocked).
- `bash scripts/check-core.sh`: standalone image reference checks.
- `python3 scripts/checks/check_startup.py`: startup simulations.
- `python3 scripts/smoke_test.py`: real API, Docker pull, digest pin, validation, persistence, deployment relationship, duplicate handling, filtering and pagination. Appends test records.
- GitHub Actions: Maven, real HTTP smoke suite, JVM restart persistence, a separate legacy database migration scenario and runtime image build. Uses the same database preparation helper as local startup. CI-only cleanup removes the disposable CI database.

## Design boundaries

No authentication or authorization, no independent deployment-runtime verification, no asynchronous pull queue, no private-registry compatibility guarantee, no full dependency security audit. The app binds to localhost by default and has powerful access to the Docker daemon. Do not expose it publicly. The OCI revision label is not independently verified. A mutable tag may change between pull and inspect; digest-pinned references are stronger. Dependency versions and the Java application implementation are intentionally retained from the reviewed edition.

## Reference documentation

- https://docs.docker.com/reference/compose-file/services/#ports — host port range allocation
- https://docs.docker.com/compose/how-tos/networking/ — discovering the published port
- https://docs.docker.com/reference/api/engine/ — daemon API version compatibility
