# EquiTrack — Project Status Dashboard

| Field            | Value                                                                |
| ---------------- | -------------------------------------------------------------------- |
| Last reviewed    | 2026-05-27                                                           |
| Reporting cadence| End of every sprint (and on any mid-sprint scope change)             |
| Detailed plan    | [delivery/implementation-plan.md](delivery/implementation-plan.md)   |

This page is the **one-screen view** of where each module stands. For the full sprint-by-sprint narrative, see the implementation plan.

---

## Programme phase

| Sprint   | Window                 | Goal                                                          | State        |
| -------- | ---------------------- | ------------------------------------------------------------- | ------------ |
| Sprint 0 | → 2026-05-22           | Foundation: per-service Flyway, shared-domain, CI gate        | ✅ Complete  |
| Sprint 1 | → 2026-05-22           | Auth + Org hierarchy browse (first releasable slice)          | ✅ Complete  |
| Sprint 2 | 2026-05-26 → 2026-06-05| Asset templates + asset registration; depreciation calc       | 🟡 In progress |
| Sprint 3 | 2026-06-09 → 2026-06-19| Custody transfers; audit consumer end-to-end                  | ⚪ Planned   |

---

## Module status

| Module                  | Stack                           | State         | Tests on disk | Notable next milestone                              |
| ----------------------- | ------------------------------- | ------------- | ------------- | --------------------------------------------------- |
| `gateway-service`       | Spring Cloud Gateway, JWT       | ✅ Stable      | 1 (JWT IT)    | Rate-limit filter with Redis backend                |
| `auth-service`          | Spring Security, Keycloak, JPA  | ✅ Stable      | 1 IT + suite  | Real OIDC redirect (Sprint 2)                       |
| `organization-service`  | JPA, ltree, PostGIS             | ✅ Stable      | 1 IT          | Boundary geometry editor in UI                      |
| `asset-core-service`    | JPA, JSON Schema, PostGIS, sync | 🟡 Active dev  | 4 (2 unit + 2 IT) | Asset registration flow end-to-end (Sprint 2)   |
| `asset-audit-service`   | Mongo, Kafka consumer           | 🟡 Active dev  | 3             | Compliance export PDF golden test                   |
| `depreciation-engine`   | JPA, calculators, reproducibility | 🟡 Active dev | 5 (unit) + 1 IT | First end-to-end run against asset-core           |
| `media-service`         | MinIO, Vault dynamic creds      | ⚪ Scaffolded  | 0             | Pre-signed PUT URL flow                             |
| `shared-domain`         | Library (tenancy, audit, mail)  | ✅ Stable      | n/a (library) | Add `BaseEntity` audit-column convention test       |
| `asset-management-ui`   | Angular 21, Tailwind, PWA       | 🟡 Active dev  | (UI smoke)    | Asset map (Leaflet + PostGIS)                       |

Legend: ✅ Stable — feature-complete for current scope · 🟡 Active dev — feature work in progress · ⚪ Scaffolded — wired but no business logic.

---

## Cross-cutting checklist

| Concern                                  | State          | Source of truth                                                  |
| ---------------------------------------- | -------------- | ---------------------------------------------------------------- |
| Java version                             | ✅ 21           | [pom.xml](../pom.xml)                                            |
| Spring Boot version                      | ✅ 3.5.14       | [pom.xml](../pom.xml)                                            |
| Angular version                          | ✅ 21.x         | [asset-management-ui/package.json](../asset-management-ui/package.json) |
| CI build + test                          | ✅ Green        | [.github/workflows/monorepo-ci-pipeline.yml](../.github/workflows/monorepo-ci-pipeline.yml) |
| CodeQL (security scan)                   | ✅ Enabled      | [.github/workflows/codeql.yml](../.github/workflows/codeql.yml)  |
| Dependabot                               | ✅ Enabled      | [.github/dependabot.yml](../.github/dependabot.yml)              |
| SonarQube                                | ⚪ Optional (gated on `SONAR_HOST_URL`) | CI pipeline             |
| Coverage reports (JaCoCo aggregated)     | ✅ Enabled      | [coverage-report/](../coverage-report/)                          |
| OpenAPI per service                      | ✅ Authored     | [contracts/openapi/](contracts/openapi/)                         |
| Kafka event schemas                      | ✅ Authored     | [contracts/events/](contracts/events/)                           |
| Actuator + Prometheus endpoint           | ✅ All services | service `application.yml`                                        |
| OpenTelemetry collector                  | ✅ Configured   | [deploy/docker/otel-collector.yaml](../deploy/docker/otel-collector.yaml) |
| Grafana dashboards                       | 🟡 Provisioned, first dashboard committed | [deploy/observability/](../deploy/observability/) |
| Vault for secrets                        | ✅ Wired        | ADR-003                                                          |
| Multi-tenancy (Hibernate `tenantFilter`) | ✅ Enforced     | [architecture/multitenancy.md](architecture/multitenancy.md)     |

---

## Known gaps / risk items

1. **Real OIDC redirect** — currently a dev-only `/token` endpoint accepts a verified Keycloak `sub` in the body; the browser-redirect flow lands in Sprint 2.
2. **Audit consumer back-pressure** — DLQ wired, but back-pressure under burst load not yet load-tested.
3. **PostGIS boundary editing** — write path landed (V4 migration); UI editor not yet built.
4. **Offline sync conflict UX** — server-side LWW + Lamport `op_id` implemented (ADR-016); the conflict-resolution UI is Sprint 4.
5. **Media-service** — scaffolded only; Sprint 2 will wire the pre-signed PUT flow and integrate with asset-core picture upload.
