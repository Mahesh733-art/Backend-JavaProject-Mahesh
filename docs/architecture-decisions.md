# Architecture Decisions

## ADR-001: Clean/Hexagonal modular monolith

- **Status:** Accepted
- **Decision:** Keep domain rules independent of frameworks, define inbound/outbound application ports, and implement HTTP, persistence, and messaging as adapters in one deployable application.
- **Reasoning:** The claim lifecycle needs a single transaction across claim state, activity history, and outbox records. A modular monolith keeps that boundary reliable while allowing adapters and modules to evolve independently.
- **Consequences:** Keep domain and application code free of Spring MVC/JPA types. Extract services only when independent scaling, ownership, or data boundaries justify the operational cost.

## ADR-002: PostgreSQL schema managed by Flyway

- **Status:** Accepted
- **Decision:** PostgreSQL is the runtime database; versioned Flyway migrations own schema changes. Hibernate validates the schema and does not create or update tables.
- **Reasoning:** Explicit migrations make schema evolution reviewable and repeatable. H2 is used only for fast automated tests; it is not treated as proof of PostgreSQL-specific behavior.
- **Consequences:** Run migration tests against PostgreSQL in CI before relying on database-specific behavior in production.

## ADR-003: Transactional outbox with bounded Kafka retries

- **Status:** Accepted
- **Decision:** Persist minimal claim lifecycle events in the same transaction as claim/activity changes. Dispatch a batch concurrently, record acknowledgements, retry failures, and mark an event dead-lettered after a configurable attempt limit.
- **Reasoning:** The database transaction cannot atomically commit to Kafka. The outbox avoids losing events while keeping the request path independent of broker availability.
- **Consequences:** Delivery is at-least-once; consumers deduplicate by event ID. Dead-lettered rows remain in the outbox for inspection and manual replay. Monitor the count and age of pending/dead-lettered rows.

## Claim submission and event publication

```mermaid
sequenceDiagram
    actor Client
    participant API as REST adapter
    participant UseCase as Claim use case
    participant DB as PostgreSQL
    participant Publisher as Outbox publisher
    participant Kafka
    Client->>API: POST /api/v1/claims
    API->>UseCase: SubmitClaim(command, authenticated identity)
    UseCase->>DB: Save claim, activity, and outbox event (one transaction)
    DB-->>UseCase: Commit
    UseCase-->>API: Claim response (no claimant email)
    API-->>Client: 201 Created
    Publisher->>DB: Read pending batch
    Publisher->>Kafka: Publish events concurrently, keyed by claim ID
    Kafka-->>Publisher: Acknowledge or fail
    Publisher->>DB: Mark published, retryable, or dead-lettered
```

## API contract and errors

REST endpoints are versioned under `/api/v1` and documented through OpenAPI. Request validation
errors return `application/problem+json` with a stable `detail` and per-field `errors` map.
Authentication failures return 401; authorization/ownership failures return 403; missing claims
return 404; invalid lifecycle transitions and optimistic-lock conflicts return 409.

## Workload query growth

The current workload endpoint performs an indexed aggregation over open claims and groups only
by market, currency, officer, and status. Reassess query plans and latency against production-like
volume before introducing a projection. If the read becomes expensive, maintain a transactional
summary/read model updated from committed lifecycle events, with reconciliation against the
claims table; do not cache totals across currencies or security scopes.
