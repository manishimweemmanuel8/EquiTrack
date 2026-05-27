# EquiTrack

> Government-grade asset ledger platform — a polyglot monorepo of six Spring Boot 3.5 microservices on Java 21, an Angular 21 admin dashboard, an event backbone on Kafka, and a Docker-Compose-native deployment model.

[![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)](pom.xml)
[![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6DB33F?logo=springboot&logoColor=white)](pom.xml)
[![Angular 21](https://img.shields.io/badge/Angular-21-DD0031?logo=angular&logoColor=white)](asset-management-ui/package.json)
[![CI](https://img.shields.io/github/actions/workflow/status/manishimweemmanuel8/EquiTrack/monorepo-ci-pipeline.yml?branch=main&label=build)](.github/workflows/monorepo-ci-pipeline.yml)
[![CodeQL](https://img.shields.io/github/actions/workflow/status/manishimweemmanuel8/EquiTrack/codeql.yml?branch=main&label=CodeQL)](.github/workflows/codeql.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

---

## Why this repository exists

EquiTrack is built to the engineering standard used by hyperscale internet services — full microservices, dedicated datastore per service, event-driven decoupling, zero-trust security, first-class observability — applied to the bounded, audit-heavy problem of public-sector asset accounting (International Financial Reporting Standards / International Public Sector Accounting Standards / internal audit — IFRS / IPSAS). It serves as both a working platform and a **portfolio reference** demonstrating:

- **Modern Java stack** — Java 21, Spring Boot 3.5, Spring Cloud 2025, Maven multi-module reactor.
- **Service-based architecture** — seven Spring Boot services, one dedicated Database (DB) per service, OpenFeign + Resilience4j synchronous, Kafka asynchronous.
- **Frontend modernization** — standalone-component Angular 21 with Tailwind, Progressive Web Application (PWA), and service-worker offline support.
- **Representational State Transfer (REST) + event contracts** — pre-written OpenAPI 3.1 specs and JavaScript Object Notation (JSON)-Schema event contracts under [`technical-docs/contracts/`](technical-docs/contracts/), validated in Continuous Integration (CI) against the implementations.
- **Refactoring & modularization** — Sprint 0 closed foundational gaps by extracting `shared-domain` and decomposing the legacy monolithic schema into per-service Flyway migrations.
- **Secure-by-default coding** — HashiCorp Vault for secrets (no plaintext on disk), JSON Web Token (JWT) validated at every hop, multi-tenant Structured Query Language (SQL) filter enforced by `HibernateTenantFilterAspect`.
- **Continuous Integration / Continuous Deployment (CI/CD) & engineering hygiene** — GitHub Actions polyglot pipeline with no-zero-tests gate, CodeQL on every push, Dependabot weekly updates, JaCoCo aggregated coverage, optional SonarQube.
- **First-class observability** — Actuator + Micrometer + OpenTelemetry → Prometheus → Grafana, with a committed default dashboard.
- **Architectural Decision Records (ADRs)** — 16 ADRs under [`technical-docs/adr/`](technical-docs/adr/) covering every load-bearing choice (database-per-service, Kafka, JWT-everywhere, label tree (ltree) hierarchy, JSON Binary (JSONB) schemas, cascading Role-Based Access Control (RBAC), offline sync, PostgreSQL Geographic Information System extension (PostGIS), MinIO).

> **Looking for a guided entry point?** Start with [`technical-docs/`](technical-docs/) — it has an index, a per-module status dashboard, getting-started guides, architecture documents, operations runbooks, and the full sprint plan.

---

## Architecture at a glance

```mermaid
flowchart LR
  client([Browser / Client])
  proxy[[Reverse proxy<br/>TLS 1.3]]

  subgraph apps[Application tier]
    gw[[gateway-service<br/>Spring Cloud Gateway]]
    auth[[auth-service]]
    org[[organization-service]]
    core[[asset-core-service]]
    dep[[depreciation-engine]]
    audit[[asset-audit-service]]
    media[[media-service]]
    ui[[asset-management-ui<br/>Angular 21]]
  end

  subgraph infra[Infrastructure]
    pg[(PostgreSQL 17)]
    mongo[(MongoDB 8)]
    redis[(Redis 7)]
    kafka{{Kafka 3.9 KRaft}}
    minio[(MinIO)]
    vault[(Vault)]
    consul[(Consul)]
    kc[(Keycloak)]
  end

  subgraph obs[Observability]
    otel{{OTel Collector}}
    prom[(Prometheus)]
    graf[[Grafana]]
  end

  client --> proxy --> gw
  ui --> gw
  gw --> auth & org & core & dep & audit & media

  auth --> pg
  org --> pg
  core --> pg
  dep --> pg
  audit --> mongo
  media --> minio
  apps -. publishes / consumes .-> kafka
  apps -. secrets .-> vault
  apps -. config .-> consul
  auth -. OIDC .-> kc
  apps -. OTLP .-> otel --> prom --> graf
```

Full Context/Container/Component/Code (C4) contexts, container, and component diagrams: [`technical-docs/architecture/blueprint.md`](technical-docs/architecture/blueprint.md).

---

## Module map

| Module                                                          | Role                                                    | Container port |
| --------------------------------------------------------------- | ------------------------------------------------------- | -------------- |
| [`gateway-service`](gateway-service/)                           | Edge router; JWT validation; routes to backend services | 18080          |
| [`auth-service`](auth-service/)                                 | Identity, RBAC, password + lifecycle, audit trail       | 18081          |
| [`asset-core-service`](asset-core-service/)                     | Asset registry, templates, custody, sync, PostGIS       | 18082          |
| [`depreciation-engine`](depreciation-engine/)                   | Calculators (Straight-Line / Declining-Balance / Sum-of-Years-Digits / Units-of-Production — SL/DB/SYD/UoP), runs, reproducibility      | 18083          |
| [`asset-audit-service`](asset-audit-service/)                   | Mongo-backed immutable event log; compliance exports    | 18084          |
| [`organization-service`](organization-service/)                 | Tenants, variable-depth org tree, asset templates       | 18085          |
| [`media-service`](media-service/)                               | MinIO-backed asset photos and custody proofs            | 18086          |
| [`shared-domain`](shared-domain/)                               | Cross-service library (tenancy, audit, mail, web utils) | (library)      |
| [`asset-management-ui`](asset-management-ui/)                   | Angular 21 admin dashboard (PWA)                        | 4200           |

For per-module state, test coverage, and next milestones see [`technical-docs/STATUS.md`](technical-docs/STATUS.md).

---

## Tech stack

| Layer            | Choice                                                                  |
| ---------------- | ----------------------------------------------------------------------- |
| Language         | **Java 21** (Temurin), **TypeScript 5**                                 |
| Backend framework| **Spring Boot 3.5.14**, **Spring Cloud 2025.0**                         |
| Frontend         | **Angular 21**, Tailwind CSS, PWA / Service Worker                      |
| Build            | Maven (multi-module reactor), npm                                       |
| Data             | PostgreSQL 17 + PostGIS, MongoDB 8, Redis 7                             |
| Event backbone   | Apache Kafka 3.9 (Kafka Raft — KRaft)                                   |
| Object store     | MinIO (S3-compatible)                                                   |
| Secrets          | HashiCorp Vault (AppRole + dynamic DB creds)                            |
| Config           | HashiCorp Consul                                                        |
| Identity         | Keycloak (OpenID Connect — OIDC)                                        |
| Resilience       | Resilience4j (circuit breaker, retry, bulkhead, time limiter)           |
| Observability    | Micrometer + OpenTelemetry → Prometheus → **Grafana**                   |
| Quality gates    | SonarQube, JaCoCo, CodeQL, Dependabot                                   |
| Containerization | Docker, Docker Compose v2 (single declarative stack for infra + apps)   |

---

## Quickstart

```bash
# 1. Clone
git clone git@github.com:manishimweemmanuel8/EquiTrack.git
cd EquiTrack

# 2. Bring up infrastructure (Postgres, Mongo, Redis, Kafka, Consul, Vault, MinIO, Keycloak, Sonar, Prometheus, Grafana)
docker compose up -d

# 3. Build all backend modules + run tests
mvn -q verify

# 4. Run the UI
cd asset-management-ui && npm ci && npm start
# Open http://localhost:4200
```

A longer walkthrough — prerequisites, port map, seed data, troubleshooting — lives in [`technical-docs/getting-started/local-development.md`](technical-docs/getting-started/local-development.md).

Useful local Uniform Resource Locators (URLs) once the stack is up:

| URL                                          | What                            |
| -------------------------------------------- | ------------------------------- |
| <http://localhost:4200>                      | Angular admin dashboard         |
| <http://localhost:18080/actuator/health>     | Gateway health                  |
| <http://localhost:18085/swagger-ui.html>     | Organization-service Swagger User Interface (UI) |
| <http://localhost:13000>                     | Grafana (admin/admin in dev)    |
| <http://localhost:19090>                     | Prometheus                      |
| <http://localhost:18090>                     | Kafka UI                        |
| <http://localhost:19000>                     | SonarQube                       |

---

## Repository layout

```
EquiTrack/
├── gateway-service/             # edge router (Spring Cloud Gateway, JWT)
├── auth-service/                # identity, RBAC, lifecycle, audit
├── organization-service/        # tenants, org tree, asset templates
├── asset-core-service/          # asset registry, custody, sync, PostGIS
├── asset-audit-service/         # Mongo-backed immutable event log
├── depreciation-engine/         # calculators, runs, reproducibility
├── media-service/               # MinIO-backed asset photos + proofs
├── shared-domain/               # cross-service library
├── asset-management-ui/         # Angular 21 admin dashboard
├── coverage-report/             # aggregated JaCoCo report
├── deploy/
│   ├── docker/                  # Dockerfiles, nginx, OTel collector
│   ├── keycloak/                # dev realm export
│   └── observability/           # Prometheus + Grafana provisioning
├── technical-docs/              # architecture, ADRs, contracts, ops
├── scripts/                     # seed and helper scripts
├── docker-compose.yml           # canonical local + dev stack
├── docker-compose.prod.yml      # production overlay
└── pom.xml                      # Maven reactor
```

---

## Documentation

The [`technical-docs/`](technical-docs/) directory is the engineering source of truth. Curated entry points:

| Doc                                                                                                                              | What                                                                  |
| -------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------- |
| [`technical-docs/README.md`](technical-docs/README.md)                                                                           | Documentation index + reading order                                   |
| [`technical-docs/STATUS.md`](technical-docs/STATUS.md)                                                                           | Per-module status, test coverage, next milestones                     |
| [`technical-docs/getting-started/`](technical-docs/getting-started/)                                                             | Onboarding for new contributors                                       |
| [`technical-docs/architecture/blueprint.md`](technical-docs/architecture/blueprint.md)                                           | C4 contexts, services, data flows, Non-Functional Requirements (NFRs) |
| [`technical-docs/architecture/multitenancy.md`](technical-docs/architecture/multitenancy.md)                                     | Variable-depth org hierarchy, dynamic asset schemas, cascading RBAC   |
| [`technical-docs/product/specification.md`](technical-docs/product/specification.md)                                             | Personas, accounting rules, acceptance criteria                       |
| [`technical-docs/adr/README.md`](technical-docs/adr/README.md)                                                                   | 16 architectural decision records                                     |
| [`technical-docs/contracts/`](technical-docs/contracts/)                                                                         | OpenAPI 3.1 + Kafka JSON-Schema contracts                             |
| [`technical-docs/operations/deployment.md`](technical-docs/operations/deployment.md)                                             | Docker-Compose deployment model                                       |
| [`technical-docs/operations/observability.md`](technical-docs/operations/observability.md)                                       | Metrics, logs, traces, dashboards                                     |
| [`technical-docs/operations/runbooks.md`](technical-docs/operations/runbooks.md)                                                 | Per-service troubleshooting                                           |
| [`technical-docs/delivery/implementation-plan.md`](technical-docs/delivery/implementation-plan.md)                               | Sprint-by-sprint progress tracker                                     |

---

## Contributing & security

- Development workflow, code style, commit conventions: [`CONTRIBUTING.md`](CONTRIBUTING.md)
- Vulnerability disclosure: [`SECURITY.md`](SECURITY.md)
- Code ownership routing: [`.github/CODEOWNERS`](.github/CODEOWNERS)

## License

Apache License 2.0 — see [`LICENSE`](LICENSE).
