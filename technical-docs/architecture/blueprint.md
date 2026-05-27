# EquiTrack — Architecture Blueprint

| Field         | Value                                                                          |
| ------------- | ------------------------------------------------------------------------------ |
| Document      | Architecture Blueprint                                                         |
| Status        | DRAFT                                                                          |
| Owner         | Platform Architecture                                                          |
| Last reviewed | 2026-05-21                                                                     |
| Related docs  | [product-specification.md](../product/specification.md), [schema.sql](schema.sql) |

---

## 1. Context & Scope

EquiTrack is a fixed-asset lifecycle and depreciation platform for organisations that must produce an independently auditable trail of every asset event — acquisition, transfer, revaluation, depreciation, and disposal — under accounting and compliance regimes (International Financial Reporting Standards / International Public Sector Accounting Standards / internal audit — IFRS / IPSAS).

This document defines the **software architecture** of EquiTrack: how the system is decomposed, how components communicate, how data flows, how it is deployed, observed, and operated, and how non-functional properties (security, reliability, scalability, observability) are achieved. Product requirements, accounting policy, and UX specifications are intentionally out of scope and live in [product-specification.md](../product/specification.md).

The platform is designed to the same engineering bar used by hyperscale, internet-scale services: full microservices, **Docker-Compose-native orchestration** (a single declarative [docker-compose.yml](../../docker-compose.yml) for infra + apps, promotable to Docker Swarm for multi-host), **dedicated datastore per service** (no shared schemas, no shared clusters), event-driven decoupling, zero-trust security, and first-class observability.

**Audience.** Backend and frontend engineers, SREs, security reviewers, compliance auditors, platform/DevOps engineers, and new contributors onboarding to the platform.

**Conventions.** This document follows the industry-standard engineering design-doc shape (Context → Goals → Non-Goals → Overview → Detailed Design → Cross-cutting concerns → Alternatives Considered → Open Questions) and is reinforced by the well-known Cloud Architecture Framework pillars (Operational Excellence, Security, Reliability, Performance & Cost, Sustainability) and Site Reliability Engineering (SRE) practice (explicit Service Level Indicators / Service Level Objectives — SLIs/SLOs, error budgets, graceful degradation, blameless postmortems). Component diagrams follow the **Context/Container/Component/Code (C4) model** (Level 1 — System Context, Level 2 — Container, Level 3 — Component for selected services).

---

## 2. Goals

| #   | Goal                                                                                              | Measurable signal                                                                                            |
| --- | ------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| G1  | Every asset state change is independently auditable, immutable, and reproducible.                 | 100 % of lifecycle mutations emit a Kafka event captured by `asset-audit-service`.                           |
| G2  | Each microservice owns a **dedicated, independent database** (no shared schemas or instances).    | One physical Database (DB) cluster (or logical equivalent in managed services) per service; no cross-service DB access. |
| G3  | Synchronous read Application Programming Interfaces (APIs) at the edge stay responsive under realistic load. | Edge 95th percentile (p95) ≤ 300 ms, 99th percentile (p99) ≤ 800 ms for read endpoints.                |
| G4  | The system degrades gracefully when any downstream dependency is unavailable.                     | All Feign calls protected by a circuit breaker with a documented fallback; all consumers have a Dead Letter Queue (DLQ). |
| G5  | Secrets never live on disk in plaintext outside developer machines.                               | All non-local environments source credentials from Vault via short-lived dynamic credentials.                |
| G6  | The platform is **Docker-Compose-native** and reproducible across environments from a single declarative stack file. | One [docker-compose.yml](../../docker-compose.yml) describes infra + apps; `docker compose up -d` is the only deployment path. |
| G7  | The platform scales horizontally without architectural change up to hyperscale ranges.            | No singletons on the write path; every service is stateless; data tier is partition-capable.                 |
| G8  | Centralised, queryable observability covers logs, metrics, and traces across every service.       | 100 % of requests carry a World Wide Web Consortium (W3C) trace context; logs, metrics, traces correlate by `trace_id`. |
| G9  | Multi-tenant hierarchical isolation with per-tenant configurable organisational structure.        | Every row carries `tenant_id`; tier depth and names are tenant-owned configuration, not platform code. See [hierarchy-and-multitenancy.md](multitenancy.md). |

## 3. Non-Goals

- ~~Multi-tenancy in v1~~ — **now a v2 goal (G9)**, specified in [hierarchy-and-multitenancy.md](multitenancy.md).
- Real-time streaming analytics or BI; reporting is batch-oriented.
- Native mobile clients in v2 (Angular web only) — *but* the offline sync API contract that any future mobile client must use is fixed in [hierarchy-and-multitenancy.md §8](multitenancy.md).
- Self-service customer onboarding (admin-provisioned).
- Edge compute / on-premise air-gapped deployment in v1.

## 4. Status Legend

Every integration in this document carries one of three tags so readers can distinguish current reality from intended design:

- `IMPLEMENTED` — code exists and is exercised at runtime.
- `SCAFFOLDED` — dependency / configuration is wired, no business logic yet.
- `PLANNED`   — intended design, not yet present in the repository.

---

## 5. Overview

EquiTrack is a Spring Cloud microservice stack fronted by an Angular Single-Page Application (SPA). A reverse proxy / Transport Layer Security (TLS) terminator (e.g. nginx, Traefik, or a managed L7 load balancer in front of the host) routes external traffic into the **Spring Cloud Gateway** container. The gateway fans out to independent backend microservice containers, each owning a **dedicated database container** and communicating synchronously through OpenFeign (guarded by Resilience4j) and asynchronously through **Apache Kafka** as the durable event backbone. All containers run on the same Docker Compose network defined by [docker-compose.yml](../../docker-compose.yml).

Operations are driven from the declarative compose file (`docker compose up -d` / `down`), secrets flow from HashiCorp **Vault** via short-lived dynamic credentials, and observability is provided as a first-class platform capability (OpenTelemetry → Prometheus / Loki / Tempo, surfaced through Grafana) covering **every** request, log line, and span.

### 5.1 C4 Level 1 — System Context

```mermaid
flowchart LR
  admin([Admin])
  auditor([Auditor])
  custodian([Custodian])
  operator([SRE / Platform Engineer])

  cdn[(CDN / Edge cache)]
  waf[(Reverse proxy<br/>TLS 1.3 termination)]

  subgraph equitrack[EquiTrack Platform - Docker Compose stack]
    sys[[EquiTrack<br/>Asset Lifecycle System]]
  end

  vault[(HashiCorp Vault<br/>dynamic secrets)]
  kafka[(Apache Kafka<br/>event backbone + tiered storage)]
  minio[(MinIO<br/>S3-compatible object store)]
  obs[(Observability Stack<br/>Prometheus / Loki / Tempo / Grafana)]
  idp[(External IdP / SSO — OIDC)]

  admin     -->|HTTPS| cdn
  auditor   -->|HTTPS| cdn
  custodian -->|HTTPS| cdn
  cdn       --> waf
  waf       --> sys
  operator  -->|docker compose / shell| sys

  sys <-.-> vault
  sys <-.-> kafka
  sys <-.-> minio
  sys -.->  obs
  sys <-.-> idp
```

---

## 6. Detailed Design

### 6.1 C4 Level 2 — Container View (Docker-Compose-native)

Each microservice is deployed as an independent container declared in [docker-compose.yml](../../docker-compose.yml), reachable to its peers over the compose network by service name. Each service has its **own dedicated database container** (logically and physically) — no cross-service DB access. External traffic enters through `gateway-service` (Spring Cloud Gateway), optionally fronted by a reverse proxy for TLS termination.

```mermaid
flowchart TD
  ui[asset-management-ui<br/>Angular SPA container]

  subgraph stack[Docker Compose stack - single host or swarm]
    subgraph edge[Edge]
      gw[gateway-service<br/>Spring Cloud Gateway]
    end

    subgraph svc[Backend services - Spring Boot 3.5 / Java 21]
      auth[auth-service]
      org[organization-service]
      core[asset-core-service]
      dep[depreciation-engine]
      audit[asset-audit-service]
    end

    subgraph data[Dedicated datastores - one container per service]
      pgAuth[(Postgres<br/>auth-db)]
      pgOrg[(Postgres<br/>organization-db<br/>+ ltree + PostGIS)]
      pgCore[(Postgres<br/>asset-core-db<br/>+ PostGIS)]
      pgDep[(Postgres<br/>depreciation-db)]
      mongoAudit[(MongoDB<br/>audit-db)]
      redisCore[(Redis<br/>core-cache)]
      redisDep[(Redis<br/>dep-cache)]
    end

    subgraph platform[Platform services]
      kafka[(Kafka - KRaft, single broker)]
      schemareg[Schema Registry<br/>Apicurio / Confluent]
      vault[(Vault<br/>KV v2 + dynamic DB creds)]
      minio[(MinIO<br/>bucket-per-service)]
      otel[OpenTelemetry Collector]
      prom[Prometheus]
      loki[Loki]
      tempo[Tempo]
      grafana[Grafana]
    end
  end

  ui -->|HTTPS| gw
  gw --> auth
  gw --> org
  gw --> core
  gw --> dep
  gw --> audit

  dep ==>|Feign + Resilience4j| core
  core ==>|Feign - JWT verify| auth
  core ==>|Feign - template + scope lookup| org
  auth ==>|Feign - scope subtree at token issuance| org

  auth  --- pgAuth
  org   --- pgOrg
  core  --- pgCore
  dep   --- pgDep
  audit --- mongoAudit
  core  --- redisCore
  dep   --- redisDep

  core  -. publishes .-> kafka
  dep   -. publishes .-> kafka
  auth  -. publishes .-> kafka
  org   -. publishes .-> kafka
  audit -. consumes .-> kafka
  kafka --- schemareg

  auth  -.-> vault
  org   -.-> vault
  core  -.-> vault
  dep   -.-> vault
  audit -.-> vault

  core  -. pre-signed S3 PUT/GET .-> minio
  audit -. Merkle anchors .-> minio
  org   -. template attachments .-> minio
  kafka -. tiered cold segments .-> minio
  otel  -. cold log/trace archive .-> minio

  auth  -. OTLP .-> otel
  core  -. OTLP .-> otel
  dep   -. OTLP .-> otel
  audit -. OTLP .-> otel
  gw    -. OTLP .-> otel
  otel  --> prom
  otel  --> loki
  otel  --> tempo
  prom  --> grafana
  loki  --> grafana
  tempo --> grafana
```

### 6.2 Service Catalogue

Each service has the following guaranteed properties: stateless application tier, dedicated database container, declared in [docker-compose.yml](../../docker-compose.yml) with explicit `depends_on` and healthchecks, scalable via `docker compose up --scale <service>=N`, isolated on a shared compose network (only `gateway-service` publishes ports to the host), and OpenTelemetry Software Development Kit (SDK) with W3C `traceparent` propagation.

#### 6.2.1 `gateway-service` — Edge

- **Responsibility.** Single entry point into the compose stack; routing, JSON Web Token (JWT) validation at edge (`PLANNED`), per-route rate limiting via Redis (`PLANNED`), request signing (`PLANNED`).
- **Tech.** Spring Cloud Gateway on WebFlux; service discovery via Consul on the compose network (`IMPLEMENTED` discovery scaffolding).
- **Data.** None.

#### 6.2.2 `auth-service` — Identity & Access

- **Responsibility.** User identity, credential verification, OpenID Connect (OIDC) federation with external Identity Provider (IdP) (`PLANNED`), JWT issuance, role assignment (`ADMIN`, `AUDITOR`, `CUSTODIAN`).
- **Data.** Dedicated Postgres cluster `auth-db` (3 nodes, sync replication, automated failover via CloudNativePG).
- **Async deps.** Produces `auth.user.events` — `PLANNED`.

#### 6.2.3 `asset-core-service` — Asset Lifecycle

- **Responsibility.** System-of-record for assets: registration, transfer, revaluation, disposal, custody.
- **Data.** Dedicated Postgres cluster `asset-core-db` (3 nodes, partition-ready by `tenant_id` / `asset_class` for future sharding); dedicated Redis cluster `core-cache` for hot reference data.
- **Sync deps.** Calls `auth-service` for token verification; called by `depreciation-engine` for current book values.
- **Async deps.** Produces `asset.lifecycle.events` using the **transactional outbox pattern** with Debezium Change Data Capture (CDC) tailing the outbox table (`PLANNED`); current code uses a direct Kafka producer (`SCAFFOLDED`).

#### 6.2.4 `depreciation-engine` — Valuation

- **Responsibility.** Periodic and on-demand depreciation runs across asset classes and policy tables; horizontally parallelisable per asset class.
- **Data.** Dedicated Postgres cluster `depreciation-db` for run history and intermediate state; dedicated Redis cluster `dep-cache` for policy tables.
- **Sync deps.** Calls `asset-core-service` for book values via OpenFeign — circuit breaker, retry, bulkhead, and time-limiter configured.
- **Async deps.** Produces `asset.depreciation.events` after each batch (`PLANNED`). Batch jobs run as scheduled invocations against the running container (host cron + `docker compose exec`, or Spring `@Scheduled` inside the service).

#### 6.2.5 `asset-audit-service` — Compliance Ledger

- **Responsibility.** Immutable, append-only record of every asset, auth, and depreciation event for audit replay; supports time-travel queries.
- **Data.** Dedicated MongoDB replica set `audit-db` with time-series collections and Time To Live (TTL)-less, write-once collections enforced at the application layer; daily Merkle-root anchoring (`PLANNED`).
- **Async deps.** Consumes all three event topics, consumer group `asset-audit`, with retry topic + DLQ (`<topic>.dlq`).
- **Sync deps.** Read-only Hypertext Transfer Protocol (HTTP) API for the User Interface (UI).

#### 6.2.6 `asset-management-ui` — Operator Experience

- Angular 17+ SPA, statically built and served from a Content Delivery Network (CDN) (`PLANNED`). Talks only to the edge over Hypertext Transfer Protocol Secure (HTTPS). Authentication via OIDC Proof Key for Code Exchange (PKCE) flow + short-lived JWT (`PLANNED`).

#### 6.2.7 `organization-service` — Tenancy & Hierarchy (`PLANNED`)

- **Responsibility.** Tenant registry; per-tenant tier definitions (`org_tier`); the org node tree (`org_node`, adjacency list + label tree (ltree) materialized path); asset template registry (JavaScript Object Notation (JSON) Schema per tenant); role-scope assignments. Owns everything in [hierarchy-and-multitenancy.md](multitenancy.md) §§2–4.
- **Data.** Dedicated Postgres cluster `organization-db` (3 nodes, sync replication) with the **ltree** and **PostgreSQL Geographic Information System extension (PostGIS)** extensions enabled. No shared instance with any other service (G2).
- **Sync deps.** Called by `asset-core-service` for template lookup and scope validation; called by `auth-service` at token issuance to resolve a user's scope subtree roots; called by the UI for org-tree Create/Read/Update/Delete (CRUD).
- **Async deps.** Produces `organization.events` (`TenantCreated`, `OrgTierPublished`, `OrgNodeCreated/Updated/Moved`, `AssetTemplatePublished`); consumed by `asset-audit-service`.
- **Why a dedicated service (not folded into `auth-service` or `asset-core-service`).** Tenancy + hierarchy is a distinct bounded context with its own lifecycle, consumers, and write cadence (admin-heavy, low Transactions Per Second — TPS) — see Architectural Decision Record ADR-017.

### 6.3 Synchronous Integration — OpenFeign + Resilience4j

Synchronous service-to-service calls use **OpenFeign** declarative clients, wrapped in **Resilience4j** decorators (circuit breaker + retry + bulkhead + time-limiter). East-west traffic stays on the internal compose network and is not published to the host; if stronger isolation is required, the compose file can be split into multiple internal networks so only `gateway-service` straddles edge and backend.

```mermaid
sequenceDiagram
  participant DE as depreciation-engine
  participant CB as Resilience4j CB
  participant AC as asset-core-service
  participant FB as Fallback (cached snapshot)

  DE->>CB: GET /api/v1/assets/{id}/book-value
  alt circuit CLOSED, dependency healthy
    CB->>AC: Feign call (HTTP/2 over compose network)
    AC-->>CB: 200 OK { bookValue, asOf }
    CB-->>DE: bookValue
  else circuit OPEN or timeout > 2 s
    CB->>FB: fallback()
    FB-->>DE: last-known cached value + stale=true
  end
```

**Idempotency.** Write-side Feign calls carry an `Idempotency-Key` header; receivers store keys in Redis with a 24 h TTL.

### 6.4 Asynchronous Integration — Kafka Event Backbone

Cross-context state propagation is asynchronous and event-driven. Producers write a domain event in the same local transaction as the state change via the **transactional outbox** pattern; **Debezium CDC** tails the outbox table and publishes to Kafka, guaranteeing at-least-once delivery without dual-write hazards. Consumers process idempotently using event-id deduplication.

| Topic                       | Producer            | Consumer(s)         | Key          | Payload (schema-registered)                       | Partitions | Retention | Status       |
| --------------------------- | ------------------- | ------------------- | ------------ | ------------------------------------------------- | ---------- | --------- | ------------ |
| `asset.lifecycle.events`    | asset-core-service  | asset-audit-service | `assetId`    | `AssetCreated / Updated / Transferred / Disposed` | 24         | 30 d hot + tiered cold | `SCAFFOLDED` |
| `asset.depreciation.events` | depreciation-engine | asset-audit-service | `runId`      | `DepreciationRunCompleted`                        | 12         | 30 d                   | `PLANNED`    |
| `auth.user.events`          | auth-service        | asset-audit-service | `userId`     | `UserLoggedIn / RoleChanged`                      | 12         | 30 d                   | `PLANNED`    |
| `organization.events`       | organization-service| asset-audit-service | `tenantId`   | `TenantCreated / OrgTierPublished / OrgNodeCreated / OrgNodeMoved / AssetTemplatePublished` | 12 | 90 d | `PLANNED` |
| `<topic>.retry`             | (consumer)          | same consumer       | original key | wrapped + attempt counter                         | matches    | 7 d       | `PLANNED`    |
| `<topic>.dlq`               | (consumer)          | ops tooling         | original key | original payload + failure metadata               | 6          | 90 d      | `PLANNED`    |

**Ordering.** Per-partition ordering by key (`assetId`, `userId`, `runId`); audit replay is partition-ordered, not globally ordered. **Schema evolution** is governed by an **Avro/JSON-Schema Registry** with backward-compatible defaults. **Tiered storage** (Kafka 3.6+ tiered storage or Confluent equivalent) offloads cold segments to object storage so long retention does not pressure broker disks.

### 6.5 Data Architecture — Database-per-Service

Per goal **G2**, every microservice owns a **dedicated, independent database container**. There is no shared physical instance, no shared schema, and no cross-service direct DB access. Inter-service data flow happens only through APIs and Kafka events. Each database container has its own named volume for durability, scheduled `pg_dump` / `mongodump` backups, and encrypted-at-rest storage on the host (`PLANNED`); for production HA, the same compose definition is reused against a managed Postgres/Mongo service or promoted to Swarm with replicated volumes.

| Service              | Engine        | Cluster name      | Topology                        | Migrations | Status        |
| -------------------- | ------------- | ----------------- | ------------------------------- | ---------- | ------------- |
| auth-service         | PostgreSQL 17 | `auth-db`         | 3-node, sync replication        | Flyway     | `PLANNED` (currently shares dev instance — `IMPLEMENTED` at schema level) |
| organization-service | PostgreSQL 17 + ltree + PostGIS | `organization-db` | 3-node, sync replication | Flyway | `PLANNED` |
| asset-core-service   | PostgreSQL 17 + PostGIS | `asset-core-db`   | 3-node, partition-ready by tenant/class | Flyway | `PLANNED`     |
| depreciation-engine  | PostgreSQL 17 | `depreciation-db` | 3-node, sync replication        | Flyway     | `PLANNED`     |
| asset-audit-service  | MongoDB 8     | `audit-db`        | 3-node replica set, write-once collections | n/a | `SCAFFOLDED` |
| asset-core-service   | Redis 7       | `core-cache`      | 3-shard, 1-replica cluster      | n/a        | `SCAFFOLDED`  |
| depreciation-engine  | Redis 7       | `dep-cache`       | 3-shard, 1-replica cluster      | n/a        | `PLANNED`     |
| platform (shared)    | MinIO         | `equitrack-<service>-<env>` buckets | 4-node distributed, EC:4 erasure coding | n/a | `PLANNED` |

**Backups and PITR.** Continuous WAL archival to object storage; nightly base backup; restore drill quarterly (`PLANNED`).
**Encryption.** TLS in transit, at-rest encryption on the storage class, application-level field encryption for PII (`PLANNED`).

### 6.6 Caching Strategy

Caches are **per-service** and treated as a latency lever, never as a system of record.

| Domain                     | Owner   | Key pattern                 | TTL   | Eviction |
| -------------------------- | ------- | --------------------------- | ----- | -------- |
| Reference / lookup data    | core    | `ref:{table}:{id}`          | 24 h  | LRU      |
| Asset book-value snapshot  | core    | `asset:{id}:book-value`     | 5 min | LRU      |
| Idempotency keys           | gateway / core | `idem:{service}:{key}` | 24 h  | TTL      |
| Depreciation policy tables | dep     | `dep:policy:{class}:{year}` | 12 h  | LRU      |
| JWT denylist               | auth    | `jwt:deny:{jti}`            | until expiry | TTL |

Writes evict the corresponding key before the database commit returns; readers refill on miss using a singleflight pattern to prevent thundering herds.

### 6.7 Object Storage — MinIO (`PLANNED`)

EquiTrack adopts **MinIO** as the platform-level S3-compatible object store, deployed in 4-node distributed mode with EC:4 erasure coding. It is treated as a shared platform service (like Kafka and Vault), but each microservice owns a **dedicated bucket** — there is no cross-service bucket sharing or shared key prefix.

| Workload                          | Bucket                       | Producer             | Lifecycle / retention                  |
| --------------------------------- | ---------------------------- | -------------------- | -------------------------------------- |
| Asset photos & attachments        | `equitrack-assets-<env>`     | asset-core-service   | versioned, 5 y, tier to cold at 90 d   |
| Audit Merkle-root anchors         | `equitrack-audit-<env>`      | asset-audit-service  | versioned + WORM, 10 y                 |
| Kafka tiered-storage cold segments| `equitrack-kafka-<env>`      | Kafka brokers        | per-topic retention                    |
| OTel cold log/trace archive       | `equitrack-otel-<env>`       | OTel collector       | 1 y                                    |
| Tenant template attachments       | `equitrack-templates-<env>`  | organization-service | versioned, until tenant deletion       |

**Credentials.** Vault issues short-lived S3 access keys per workload via the AWS secrets engine pointed at MinIO's Security Token Service (STS) endpoint. Workloads authenticate to Vault using AppRole credentials injected through compose secrets/env (same pattern as DB creds — §7.1). No long-lived keys on disk.

**Encryption.** Server-Side Encryption with S3-managed keys (SSE-S3) at rest with keys rotated via Vault transit; TLS in transit; MinIO sits on the internal compose network so only stack services can reach it.

**Direct-upload flow.** For large binaries (asset photos, scans uploaded from low-bandwidth field devices), services mint **pre-signed PUT Uniform Resource Locators (URLs)** so clients upload bytes directly to MinIO without proxying through the Java Virtual Machine (JVM) tier. Full sequence and contract live in [hierarchy-and-multitenancy.md §7](multitenancy.md).

See ADR-018 for the rationale and rejected alternatives.

---

## 7. Cross-Cutting Concerns

### 7.1 Security & Compliance

- **Edge.** Reverse proxy in front of `gateway-service` terminates TLS 1.3; optional WAF / DDoS protection at the network boundary (`PLANNED`).
- **Identity.** OIDC federation with the customer's IdP; `auth-service` issues short-lived JWTs (signing key in Vault, rotated automatically). JWTs validated at the gateway and re-validated per service (defence in depth).
- **Authorisation.** Role model: `ADMIN`, `AUDITOR`, `CUSTODIAN`. Method-level `@PreAuthorize` (`PLANNED`); coarse Role-Based Access Control (RBAC) at the gateway.
- **Secrets.** HashiCorp Vault with **Key/Value (KV) v2** for static secrets and **dynamic database credentials** (short-lived, rotated automatically). Workloads authenticate to Vault via **AppRole** with role-id/secret-id injected through compose secrets — no static Vault tokens baked into images.
- **Transport.** TLS 1.3 at the edge; the internal compose network is not published to the host. Application-level TLS between containers (`PLANNED`) is the upgrade path if east-west encryption becomes a requirement.
- **Audit immutability.** Lifecycle events flow through Kafka into MongoDB collections that reject updates and deletes at the application layer; **daily Merkle-root anchoring** (hash of all audit events for the day, signed and exported externally) prevents undetected tampering at the storage layer (`PLANNED`).
- **Supply chain.** Container images built reproducibly via BuildKit; SBOMs generated per build (`PLANNED`).
- **Threat model (STRIDE highlights).**
  - *Spoofing* — JWT + Vault AppRole.
  - *Tampering* — Merkle-anchored audit.
  - *Repudiation* — every mutation produces an immutable Kafka event.
  - *Information disclosure* — Vault-managed secrets, encrypted-at-rest, Personally Identifiable Information (PII) redactors in structured logs.
  - *Denial of service* — edge reverse proxy + gateway rate limiting + Resilience4j bulkheads + horizontal `--scale` headroom.
  - *Elevation of privilege* — per-service role re-validation, least-privilege container users.

### 7.2 Reliability (SRE)

| User journey                          | Service Level Indicator (SLI) | Service Level Objective (SLO) target |
| ------------------------------------- | ---------------------------- | ------------------ |
| Login                                 | Success rate, latency p95    | 99.95 % / ≤ 400 ms |
| Asset read                            | Success rate, latency p95    | 99.95 % / ≤ 300 ms |
| Asset write                           | Success rate, latency p95    | 99.9 % / ≤ 800 ms  |
| Monthly depreciation batch completion | Batch finishes within window | 99.5 % within 30 min |
| Audit event ingestion lag             | Consumer lag (records, p95)  | ≤ 5 000 records    |
| Edge availability                     | 2xx / total                  | 99.99 % monthly    |

Error-budget policy: when monthly burn exceeds 50 % of allocation, all feature work in the offending domain freezes until the budget recovers. Burn-rate alerts wired at 2 %/h (fast) and 5 %/6 h (slow) thresholds.

**Graceful-degradation matrix** (when a dependency is OPEN):

| Caller              | Dependency       | Fallback                                                  |
| ------------------- | ---------------- | --------------------------------------------------------- |
| gateway             | any backend      | 503 + `Retry-After`; serve cached read where possible     |
| asset-core          | auth-service     | reject write, allow cached reads (JWKS cache 10 min)      |
| depreciation-engine | asset-core       | use last-known cached book value, mark result `stale`     |
| asset-audit         | kafka (consumer) | pause partition, alert, rewind to last committed offset   |
| any service         | own database     | shed load, return 503 with backoff; operator scales replicas via `docker compose up --scale` |

**High availability + DR.** For multi-host availability, the same compose file is deployed to multiple hosts behind the reverse proxy, or lifted to **Docker Swarm** for built-in scheduling and overlay networking (`PLANNED`). Data tier sync-replicated within region. **RTO 30 min, RPO 1 min** for primary stores; **RPO 0** for Kafka (RF ≥ 3, min.insync.replicas ≥ 2 when running multi-broker). Cross-region async replica and DR runbook (`PLANNED`).

### 7.3 Operational Excellence — Docker-Compose-native

- **Orchestration.** Docker Compose is the **canonical runtime**. One container per service declared in [docker-compose.yml](../../docker-compose.yml), scaled with `docker compose up --scale <service>=N` on a single host or promoted to **Docker Swarm** for multi-host scheduling (`PLANNED`).
- **Packaging.** Each service builds a single OCI image via [deploy/docker/](../../deploy/docker/); environment differences are absorbed by `.env` files and compose overrides (e.g. `docker-compose.prod.yml`).
- **Promotion.** Promotion between `dev → staging → prod` is a pull request that updates image tags / `.env` for the target host; deployment is `docker compose pull && docker compose up -d`.
- **Continuous Integration (CI).** GitHub Actions: build → unit + integration tests → container build (BuildKit) → push to registry → trigger deploy on the target host (`PLANNED`).
- **Resilience primitives.** Per-service healthchecks (`healthcheck:` in compose), `depends_on: condition: service_healthy` for startup ordering, `restart: unless-stopped` policies, and graceful shutdown hooks tied to Kafka offset commits.
- **Local developer loop.** `docker compose up -d` brings the whole stack up on a laptop; iterate on a single service by rebuilding its image (`docker compose up -d --build <service>`) without restarting the rest.
- **Runbooks.** One per service under `technical-docs/runbooks/` (`PLANNED`).

### 7.4 Observability — In-Scope, First-Class, Centralised

Observability is a **product requirement**, not an afterthought. The platform ships with a centralised stack that covers logs, metrics, and traces under a single correlation identifier (`trace_id`), and exposes them through a single pane of glass (Grafana).

**Pipeline.**

```
Applications  →  OpenTelemetry SDK (auto + manual)
              ↓ OTLP/gRPC
       OpenTelemetry Collector (DaemonSet + Gateway)
              ↓
   ┌──────────┼──────────────────┬─────────────┐
   ▼          ▼                  ▼             ▼
Prometheus  Loki              Tempo         Object storage
(+ Thanos) (logs)            (traces)       (long-term)
   │          │                  │
   └──────────┴────► Grafana ◄───┘
                       │
                       ▼
                  Alertmanager → PagerDuty / Slack
```

- **Logs.** Structured JSON only; W3C `traceparent` propagated as `trace_id` field; PII redactors at log encoder. Shipped via OTel Collector to **Loki**, indexed by service + level + trace_id labels. Retention: 30 d hot, 1 y cold in object storage.
- **Metrics.** Spring Boot Actuator + Micrometer exposing Prometheus endpoints; **Prometheus** scrapes via `ServiceMonitor`; **Thanos** provides long-term storage, global query, and downsampling. RED + USE method dashboards per service; Kafka consumer lag, Resilience4j circuit-state, JVM, and DB-pool metrics standard.
- **Traces.** OpenTelemetry auto-instrumentation across Feign, Kafka producer/consumer, JDBC, and Mongo driver; exported via OTLP to **Tempo**; head-based sampling 100 % for errors, 5 % baseline. Trace-to-logs and trace-to-metrics linking in Grafana.
- **Profiling.** Continuous profiling via **Pyroscope** (`PLANNED`) for CPU/memory hotspots.
- **Dashboards & alerts.** One Grafana dashboard per SLI; alerts defined as code in the GitOps repo; **SLO + burn-rate** alerts via Sloth/Pyrra (`PLANNED`); paging through Alertmanager → PagerDuty.
- **Audit logging.** All admin actions and security-sensitive events emit a separate audit log stream into Kafka → `asset-audit-service`, distinct from operational logs.

### 7.5 Performance & Scalability

- **Stateless application tier.** Every service is stateless and horizontally scalable; no in-process queues, no local files on the write path.
- **Horizontal scaling.** Scale stateless services with `docker compose up --scale <service>=N` (or Swarm `replicas:` when promoted); the gateway load-balances across replicas via the compose network's built-in DNS round-robin.
- **Database scaling.** Read replicas per cluster; logical sharding keys (`tenant_id`, `asset_class`) defined now to enable later partitioning without schema change.
- **Kafka.** 24 partitions on the hottest topic (`asset.lifecycle.events`) sized for a forecast 10× current load with linear consumer parallelism headroom. Tiered storage decouples retention from broker disk.
- **Caching.** Per-service Redis clusters absorb hot reads; CDN absorbs static assets.
- **Backpressure.** Reactive WebFlux at the gateway; bounded thread pools and bulkheads in synchronous services; Kafka consumer concurrency tuned per topic.

### 7.6 Cost & Sustainability

- **Cost.** Right-size container resource limits (`deploy.resources.limits` in compose) based on observed usage; consolidate stateless containers onto fewer hosts; reserved capacity for the data tier; object-storage tiers for cold logs/traces/Kafka segments.
- **Sustainability.** Schedule depreciation batches off-peak; default to autoscaling rather than over-provisioning; prefer regions with documented low-carbon energy mix.

---

## 8. Alternatives Considered

| Decision                  | Chosen                              | Alternative                       | Why                                                                         |
| ------------------------- | ----------------------------------- | --------------------------------- | --------------------------------------------------------------------------- |
| Orchestration             | Docker Compose (Swarm-ready)        | Kubernetes / Nomad / ECS          | Compose keeps the deployment surface small enough to operate without a platform team; promotion to Swarm covers multi-host needs without re-platforming. |
| Integration style         | Hybrid Feign + Kafka                | REST-only                         | Audit must not block user-facing writes; Kafka decouples.                   |
| Persistence isolation     | **Database per service**            | Shared instance with schemas      | True bounded-context independence, independent scaling and failure domains. |
| Reliable event publication| Transactional outbox + Debezium CDC | Direct producer in same Tx        | Avoids dual-write hazard; survives broker outages without losing events.    |
| Secrets                   | Vault + dynamic DB creds via AppRole | `.env` / static Vault tokens     | Short-lived per-workload credentials, full audit trail; no long-lived tokens in images. |
| Sync resilience library   | Resilience4j                        | Hystrix / Spring Retry alone      | Hystrix is maintenance-mode; Resilience4j is modular and Micrometer-native. |
| Observability stack       | OpenTelemetry → Prom/Loki/Tempo + Grafana | ELK + Jaeger split, vendor APM | Single OTel pipeline, open standards, no vendor lock-in, label-based queries. |
| Service discovery + config | Consul on the compose network      | Eureka / static DNS               | Already present for KV config; gives services dynamic discovery without an extra runtime. |
| Edge framework            | Spring Cloud Gateway                | Zuul 1, Nginx + Lua               | Reactive, integrates cleanly with the rest of the Spring stack.             |
| Schema governance         | Schema Registry (Apicurio / Confluent) | JSON Schema in repo            | Producer/consumer compatibility enforced at publish time, not at runtime.   |

---

## 9. Open Questions / Roadmap

1. **Schema registry** — Confluent Schema Registry vs. Apicurio (license, OSS posture, Avro vs. JSON-Schema preference).
2. **Multi-host orchestration** — stay on single-host Docker Compose vs. promote to Docker Swarm vs. revisit Kubernetes; decision driven by load and ops capacity.
3. **API versioning** — URI path (`/api/v1`) vs. header-based; deprecation policy and sunset headers.
4. **Multi-region** — active-passive (DR only) vs. active-active with conflict-free replicated data; ties to multi-tenancy decision.
5. ~~**Multi-tenancy**~~ — **resolved for v2** in [hierarchy-and-multitenancy.md](multitenancy.md) §2: row-level isolation with `tenant_id` propagation; stack-per-tenant deferred to v3 for regulated deployments.
6. **Disaster-recovery drills** — cadence, ownership, success criteria; tabletop quarterly, live game-day biannually.
7. **Continuous profiling** — Pyroscope adoption timeline.
8. **FinOps** — per-service cost attribution (container resource usage × host cost) and chargeback model.

---

## 10. Appendix — ADR Seed List

Full ADRs to be written under `technical-docs/adr/` (`PLANNED`). Seeds:

- **ADR-001** Database-per-service: dedicated cluster per microservice.
- **ADR-002** Apache Kafka as the cross-service integration backbone.
- **ADR-003** HashiCorp Vault for runtime secrets with AppRole auth and dynamic DB credentials.
- **ADR-005** Resilience4j for synchronous resilience patterns.
- **ADR-006** Transactional outbox + Debezium CDC for reliable Kafka publication.
- **ADR-007** JWT validation re-performed at every service, not only at the gateway.
- **ADR-009** OpenTelemetry as the single instrumentation standard for logs, metrics, and traces.
- **ADR-010** Schema Registry as the source of truth for Kafka event contracts.
- **ADR-012** Adjacency list + ltree materialized path for org hierarchy.
- **ADR-013** JSON Binary (JSONB) + per-tenant JSON Schema for dynamic asset attributes.
- **ADR-014** Cascading RBAC scoped by org subtree.
- **ADR-015** PostGIS for asset and admin-boundary geospatial queries.
- **ADR-016** Offline sync via per-device Lamport `op_id` + Last-Writer-Wins (LWW) conflict resolution with audit recovery.
- **ADR-017** Dedicated `organization-service` (vs. extending `auth-service` or `asset-core-service`).
- **ADR-018** MinIO as the platform object store (S3-compatible, bucket-per-service, Vault-issued credentials).
- **ADR-019** Per-tenant variable-depth hierarchy via `org_tier` configuration.
