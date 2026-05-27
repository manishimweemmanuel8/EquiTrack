# Repository Tour

Where everything lives in the EquiTrack monorepo, and why.

## Top-level layout

```
EquiTrack/
├── gateway-service/             ← edge router (Spring Cloud Gateway, JSON Web Token — JWT)
├── auth-service/                ← identity, Role-Based Access Control (RBAC), lifecycle, audit
├── organization-service/        ← tenants, org tree, asset templates
├── asset-core-service/          ← asset registry, custody, sync, PostgreSQL Geographic Information System extension (PostGIS)
├── asset-audit-service/         ← Mongo-backed immutable event log
├── depreciation-engine/         ← calculators, runs, reproducibility
├── media-service/               ← MinIO-backed asset photos + proofs
├── shared-domain/               ← cross-service library (tenancy, audit, mail)
├── asset-management-ui/         ← Angular 21 admin dashboard
├── coverage-report/             ← aggregated JaCoCo report
├── deploy/
│   ├── docker/                  ← Dockerfiles, nginx config, OTel collector
│   └── keycloak/                ← dev realm export
├── technical-docs/              ← you are here
├── scripts/                     ← seed and helper scripts
├── docker-compose.yml           ← canonical local + dev stack
├── docker-compose.prod.yml      ← production overlay
└── pom.xml                      ← multi-module Maven reactor
```

## A backend service, dissected

Every backend service follows the same skeleton. Take `auth-service` as the example:

```
auth-service/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/rw/equitrack/auth/
    │   │   ├── AuthServiceApplication.java   ← Spring Boot entry point
    │   │   ├── config/                       ← @Configuration classes
    │   │   ├── domain/                       ← Java Persistence API (JPA) entities (AppUser, Role, ...)
    │   │   ├── repo/                         ← Spring Data repositories
    │   │   ├── service/                      ← business logic
    │   │   ├── security/                     ← JWT issuance, scope policy
    │   │   ├── lifecycle/                    ← account, invitation, reset
    │   │   ├── audit/                        ← JPA-backed audit trail
    │   │   ├── events/                       ← Kafka event publishers
    │   │   └── web/                          ← @RestController + Data Transfer Objects (DTOs)
    │   └── resources/
    │       ├── application.yml               ← runtime config
    │       ├── bootstrap.yml                 ← Consul/Vault bootstrap
    │       └── db/migration/                 ← Flyway V1, V2, ... migrations
    └── test/
        ├── java/
        │   ├── AbstractPostgresIT.java       ← Testcontainers base class (Integration Test — IT)
        │   └── AuthFlowTests.java            ← integration tests
        └── resources/
            ├── application-it.yml            ← IT profile overrides
            └── init/create-schema.sql        ← schema bootstrap for IT
```

This shape is identical across `organization-service`, `asset-core-service`, `depreciation-engine`, `asset-audit-service`. New services start by copying this layout.

## The shared-domain library

```
shared-domain/
└── src/main/java/rw/equitrack/shared/
    ├── domain/        ← BaseEntity, TenantAwareEntity, @FilterDef
    ├── tenant/        ← TenantContext, ScopeContext (thread-local)
    ├── audit/         ← AuditEvent, AuditService interfaces
    ├── mail/          ← MailSender abstraction (LoggingMailSender for dev)
    └── web/           ← ErrorResponse, PageRequest/PageResponse
```

Everything in `shared-domain` is consumed by every backend service. Keep it small, dependency-free at the Spring level, and stable — breaking changes here cascade everywhere.

## The Angular User Interface (UI)

```
asset-management-ui/
└── src/app/
    ├── core/          ← services (Hypertext Transfer Protocol — HTTP clients), guards, interceptors, OpenTelemetry (OTel)
    ├── shared/
    │   ├── layout/    ← app shell, top bar, side nav
    │   └── ui/        ← reusable presentational components
    └── features/      ← one folder per feature area
        ├── account/   ← profile, password reset, accept invite
        ├── admin/     ← tenant, user, role, invitation, audit, nodes, tiers
        ├── assets/    ← asset list, detail, register, template editor
        ├── depreciation/
        ├── map/
        ├── org/
        ├── transfers/
        ├── login/
        └── landing/
```

Standalone components only — no NgModules in new code. Routing is configured in [`app.routes.ts`](../../asset-management-ui/src/app/app.routes.ts).

## Documentation in this folder

See [../README.md](../README.md) for the documentation index. Headlines:

- **architecture/** — how it's built (system context, services, multi-tenancy)
- **product/** — what it does (personas, accounting rules)
- **contracts/** — inter-service interfaces (OpenAPI + Kafka schemas)
- **adr/** — every Architectural Decision Record (ADR) with alternatives and consequences
- **operations/** — deploy, observe, troubleshoot
- **delivery/** — sprint-by-sprint progress + recorded demos

## Continuous Integration (CI)

Two workflows under [`.github/workflows/`](../../.github/workflows/):

- **`monorepo-ci-pipeline.yml`** — path-based change detection, per-service test matrix, no-zero-tests gate, optional SonarQube, optional UI test.
- **`codeql.yml`** — weekly + per-push CodeQL scan for Java and TypeScript.

Dependabot weekly updates are configured in [`.github/dependabot.yml`](../../.github/dependabot.yml).
