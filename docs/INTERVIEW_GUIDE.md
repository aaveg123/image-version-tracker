# Interview Guide — Image Version Tracker

## 60-second explanation

Image Version Tracker is a Spring Boot backend that captures Docker image metadata and associates deployment events with the exact image version reported by a CI/CD caller. It addresses the problem that tags such as `latest` are mutable. The service pulls and inspects an image through Docker Engine, stores its image ID and repository digest in PostgreSQL, and exposes paginated APIs to query image and deployment history. Deployments reference image versions through a many-to-one JPA relationship. The service records caller-reported deployment events; it does not itself deploy or independently verify runtime state.

## Core design decisions

### Why store both image ID and repository digest?

The local image ID identifies the image configuration/content known to the Docker daemon. A repository digest identifies a registry manifest or manifest index. They are different identifiers with different scopes. The service stores both when available and prefers the repository digest as the tracked version, falling back to image ID if no digest is available.

### Why PostgreSQL?

The domain has structured entities and a clear relationship: many deployment events can reference one image capture. PostgreSQL provides relational integrity, indexes, transactions and flexible querying for deployment history.

### Why DTOs?

DTOs keep the API contract separate from JPA entities, prevent accidental exposure of persistence internals and allow response fields to evolve independently.

### Why `@ManyToOne(fetch = LAZY)`?

Many deployments may use the same image version. Lazy loading avoids loading the related image when it is not needed. The repository uses an entity graph for history queries so the required image metadata is fetched as part of the query and avoids the classic N+1 query pattern.

### Why pagination?

Deployment and image histories grow over time. Pagination bounds response size and database work. The application caps page size to prevent unbounded requests.

### Why Flyway instead of `ddl-auto=update`?

Versioned migrations make schema changes explicit, repeatable and reviewable. Hibernate validates the resulting schema rather than silently changing it at application startup.

## Failure cases to discuss

- Docker daemon unavailable: log the root exception on the server and return a sanitized 502 response.
- Image not found: preserve Docker's typed not-found exception and return 404; some registry stream failures are generic upstream failures and return 502.
- Pull timeout: stop waiting and return a gateway error; a future design should make pulls asynchronous.
- Duplicate deployment ID: pre-check for a friendly response and rely on a database unique constraint for concurrent requests; map the constraint violation to 409.
- Historical deployment without image reference: preserve the record and return null image metadata until the correct relationship is repaired through a reviewed migration/data fix.

## Honest limitations

- Deployment status is supplied by the caller; the service does not prove that the workload is running.
- Docker pull is synchronous.
- Authentication/authorization is not yet implemented; this must be added before exposing the API beyond a trusted local environment.
- Unit tests mock Docker and repositories. The CI workflow is configured for real Docker/PostgreSQL API smoke tests and restart persistence; only claim those passed once a CI run proves it. Testcontainers-based isolated repository tests are future work.
- Multi-platform image digests need careful interpretation: an index digest is not necessarily the platform-specific manifest digest. Mutable tags can race with another Docker actor; pin the digest for exact captures. The OCI revision label is not proof of Git provenance.

## Likely interviewer questions

1. Why are tags mutable, and why is a digest useful?
2. Explain image ID versus repository digest.
3. What is the N+1 query problem and how does an entity graph help?
4. Why is the deployment-to-image relationship many-to-one?
5. What happens if two requests use the same deployment ID concurrently?
6. Why use a unique database constraint in addition to an application check?
7. Why is a Docker daemon socket sensitive?
8. How would you make image pulls asynchronous?
9. How would you authenticate CI/CD callers?
10. How would you verify actual Kubernetes rollout state?
