# Claims Management API v2

Claims-management assessment project rebuilt as a Clean/Hexagonal Architecture application.
The core domain and use cases do not depend on Spring MVC or JPA: HTTP, PostgreSQL, and Kafka
are adapters around application ports.

## Stack

- Java 17 and Spring Boot 3.5
- Spring Data JPA and PostgreSQL
- Flyway database migrations
- Spring Security (stateless HTTP Basic demo identities)
- REST API with Swagger UI / OpenAPI
- Kafka lifecycle events through a transactional outbox (opt-in)
- JUnit 5, Mockito, and H2-backed integration tests

## Run

Create a PostgreSQL database named `claims`, then configure:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/claims"
$env:DB_USERNAME = "claims_app"
$env:DB_PASSWORD = "your-local-db-password"
$env:CLAIMANT_PASSWORD = "your-local-claimant-password"
$env:OFFICER_PASSWORD = "your-local-officer-password"
$env:MANAGER_PASSWORD = "your-local-manager-password"
.\mvnw.cmd spring-boot:run
```

The database user must be allowed to apply Flyway DDL. Flyway creates the schema on startup;
Hibernate validates it and will not create or alter tables. Configure all three non-empty
account passwords before startup. The example identities are `claimant@example.com`,
`officer@example.com`, and `manager@example.com`; usernames are configurable with
`CLAIMANT_USERNAME`, `OFFICER_USERNAME`, and `MANAGER_USERNAME`.

Run tests locally with `.\mvnw.cmd test`. By default, tests use an isolated in-memory H2 database
and require no local PostgreSQL or Kafka service. To run the full suite against a local PostgreSQL
database, set `TEST_DB_URL`, `TEST_DB_DRIVER`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD`, and
`TEST_DB_DIALECT` before running `.\mvnw.cmd clean verify`.

GitHub Actions runs `clean verify` on Java 17 with PostgreSQL 16 as a service container. This
executes the Flyway migrations and full integration suite against PostgreSQL on every branch push
and pull request targeting `main`; the local H2 mode remains available for fast development.

OpenAPI UI: `http://localhost:8080/swagger-ui.html`

## API

All business endpoints are under `/api/v1`:

| Method | Path | Purpose |
|---|---|---|
| POST | `/claims` | Submit a claim |
| GET | `/claims/{id}` | Retrieve a claim |
| GET | `/claims/{id}/activities` | Retrieve its activity history |
| GET | `/claims` | Search claims with pagination |
| POST | `/claims/{id}/pickup` | Officer picks up an unassigned submitted claim |
| POST | `/claims/{id}/assignment` | Manager assigns/reassigns a claim |
| POST | `/claims/{id}/review` | Start review |
| POST | `/claims/{id}/information-requests` | Request claimant information |
| POST | `/claims/{id}/information` | Provide requested information |
| POST | `/claims/{id}/decisions` | Approve or reject |
| POST | `/claims/{id}/settlement` | Settle an approved claim |
| GET | `/workload` | Open-claim counts and exposure |

Claimants can access only claims belonging to their authenticated identity. Officers can access
their assigned claims and perform workflow actions on them; managers can assign claims and view
team workload. Claim responses intentionally omit claimant email; claimant identity is derived
from authentication rather than echoed back in API payloads. The workflow is
`SUBMITTED → IN_REVIEW → AWAITING_INFORMATION → IN_REVIEW → APPROVED/REJECTED → SETTLED`.
Invalid transitions and concurrent updates return HTTP 409.
Exposure is grouped by market and currency; rejected and settled claims are excluded.
Invalid request bodies return `application/problem+json` with a stable `detail` and a field-keyed
`errors` map.

For production deployments, terminate TLS at a trusted ingress and apply request rate limits
there. The application can require HTTPS with `CLAIMS_REQUIRE_HTTPS=true`; when TLS terminates
at a proxy, set `SERVER_FORWARD_HEADERS_STRATEGY=framework` only when that proxy sanitizes
forwarded headers. The demo HTTP Basic users are not a production identity system.

## Kafka

Lifecycle events are written to `claim_event_outbox` in the same transaction as the claim and
activity updates. Publishing is disabled by default. To enable it, provide a broker and set:

```powershell
$env:KAFKA_BOOTSTRAP_SERVERS = "localhost:9092"
$env:CLAIMS_KAFKA_ENABLED = "true"
```

Events are published to `claims.lifecycle.v1`, keyed by claim ID. Delivery is at-least-once;
consumers should deduplicate using the event ID. The event payload excludes claimant contact
details and incident descriptions. Each polling batch is dispatched concurrently and waits at
most `CLAIMS_KAFKA_PUBLISH_TIMEOUT_SECONDS` for acknowledgements. Failed events are retried up
to `CLAIMS_KAFKA_MAX_ATTEMPTS` times (default 10); after that they receive `dead_lettered_at`
in the outbox and are excluded from automatic dispatch. Inspect and replay dead-lettered rows
through an operator-controlled process after correcting the underlying issue.

## Architecture records and test coverage

See [docs/architecture-decisions.md](docs/architecture-decisions.md) for the architecture decisions,
API error contract, event flow, and workload scaling approach. Tests cover invalid HTTP request
validation, owner/role checks, officer workload scoping, competing pickups, and concurrent Kafka
batch dispatch/retry behavior. CI exercises migrations against PostgreSQL; H2 remains a fast local
test option, not a substitute for the PostgreSQL CI run.

## Package layout

`domain` contains framework-independent claims and lifecycle rules. `application.port.in`
defines use cases; `application.port.out` defines persistence/event contracts.
`application.service` implements the use cases. `adapter.in` exposes REST and security;
`adapter.out` implements PostgreSQL/JPA and Kafka integrations. `config` holds application
infrastructure configuration.

Demo HTTP Basic users are in-memory for assessment/dev only. Use an organization identity
provider and TLS in a production deployment.
