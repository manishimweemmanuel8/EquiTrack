# EquiTrack Implementation Plan & Progress Tracker

> Living document. Update at the end of every sprint (and on any mid-sprint scope change). Source of the agile roadmap is the approved plan at `~/.claude/plans/first-resolve-the-gaps-unified-deer.md`; that file is the *why*, this one is the *what's done / what's next*.

**Cadence:** 2-week sprints. Every sprint ends with a deployable, demoable slice.
**Definition of Done (per feature):** Flyway migration · Java Persistence API (JPA) entity + `@Filter("tenantFilter")` · Representational State Transfer (REST) controller + OpenAPI updated · integration test (happy path + cross-tenant isolation + auth scope) · User Interface (UI) verified in browser against `docker compose up` · [docker-compose.yml](../../docker-compose.yml) updated if a new service/dependency is introduced · demo recorded · product-spec acceptance criteria ticked.

---

## Status legend

`[x]` done · `[~]` in progress · `[ ]` not started · `[!]` blocked (note reason)

---

## Sprint 0 — Gap Resolution (foundation, no user-facing features)

**Window:** completed 2026-05-22. **Outcome:** all foundational gaps closed; reactor builds green.

- [x] Scaffold `organization-service` module (pom, app class, bootstrap.yml, application.yml on port 18085, schema `organization`, test) — registered in root [pom.xml](../../pom.xml).
- [x] Replace placeholder [schema.sql](../architecture/schema.sql) with per-service Flyway `V1` migrations:
  - [x] [organization-service V1](../../organization-service/src/main/resources/db/migration/V1__init_tenant_and_hierarchy.sql) — `tenant`, `org_tier` (Architectural Decision Record ADR-019), `org_node` with label tree (ltree) + Generalized Search Tree (GIST) index.
  - [x] [auth-service V1](../../auth-service/src/main/resources/db/migration/V1__init_identity_and_rbac.sql) — `app_user`, `role`, `user_role_scope` (ltree `scope_root` for ADR-014 Role-Based Access Control — RBAC).
  - [x] [asset-core-service V1](../../asset-core-service/src/main/resources/db/migration/V1__baseline.sql) — extension baseline only.
  - [x] [depreciation-engine V1](../../depreciation-engine/src/main/resources/db/migration/V1__baseline.sql) — extension baseline only.
- [x] Add MinIO (ADR-018) to [docker-compose.yml](../../docker-compose.yml). Keycloak also added to compose.
- [x] Establish [technical-docs/contracts/openapi/](../contracts/openapi/) — one stub per service.
- [x] Establish [technical-docs/contracts/events/](../contracts/events/) — JavaScript Object Notation (JSON) Schemas for `asset.lifecycle.events.v1`, `organization.events.v1`, `auth.user.events.v1`.
- [x] Add `shared-domain` Maven module — [BaseEntity](../../shared-domain/src/main/java/rw/equitrack/shared/domain/BaseEntity.java), [TenantAwareEntity](../../shared-domain/src/main/java/rw/equitrack/shared/domain/TenantAwareEntity.java) (with `@FilterDef("tenantFilter")`), [TenantContext](../../shared-domain/src/main/java/rw/equitrack/shared/tenant/TenantContext.java).
- [x] Continuous Integration (CI) no-zero-tests gate in [monorepo-ci-pipeline.yml](../../.github/workflows/monorepo-ci-pipeline.yml); new path filters + matrix entries for `organization-service` and `shared-domain`.
- [x] Backfill ADRs [001](../adr/ADR-001-database-per-service.md)–[010](../adr/ADR-010-schema-registry.md); index updated. (ADR-004 / 008 / 011 removed when the platform standardised on Docker Compose.)
- [x] Side-effect fix: add per-service `src/test/resources/{application,bootstrap}.yml` disabling Consul/Vault so `contextLoads` runs without external infra. **All 9 reactor modules build green.**

**Verification recorded:** `docker compose config -q` ✓ · `mvn verify` ✓ (6 tests passed) · `ng build` ✓ · all V1 migrations applied against Postgres 17 ✓.

---

## Sprint 1 — Auth + Org Hierarchy Browse  *(first releasable slice)*

**Window:** completed 2026-05-22. **Outcome:** vertical slice green end-to-end — tenant admin signs in, browses their org tree, provisions a user; cross-tenant isolation enforced at Structured Query Language (SQL) layer (Hibernate `tenantFilter`) and proven by Integration Test (IT).

> Scope change 2026-05-22: real Keycloak OpenID Connect (OIDC) redirect deferred to Sprint 2; Sprint 1 ships a dev-mode `/token` endpoint that accepts a verified Keycloak `sub` in the request body. Keycloak realm export is committed for the redirect flow to land against without further design work.

### organization-service
- [x] JPA entities: `Tenant`, `OrgTier`, `OrgNode` (extends `TenantAwareEntity` where applicable).
- [x] Repositories with `@Filter("tenantFilter")` activated by `TenantContext` (via `HibernateTenantFilterAspect` so the filter lands on the same Session as `@Transactional` controller methods).
- [x] Endpoints (updated in [openapi/organization-service.yaml](../contracts/openapi/organization-service.yaml)):
  - [x] `POST /tenants` · `GET /tenants/{id}`
  - [x] `POST /tenants/{id}/tiers` (ADR-019)
  - [x] `POST /org-nodes` (computes ltree path from parent)
  - [x] `PATCH /org-nodes/{id}/move` (atomic descendant rewrite per ADR-012)
  - [x] `GET /org-nodes?root={path}` (subtree query using ltree `<@`)
- [x] Emits `organization.events.v1` via direct `KafkaTemplate` (outbox deferred to Sprint 9).

### auth-service
- [x] Keycloak realm + client config — [deploy/keycloak/realm-export.json](../../deploy/keycloak/realm-export.json).
- [x] JPA entities: `AppUser`, `Role`, `UserRoleScope`.
- [x] EquiTrack JSON Web Token (JWT) issuance (HMAC with SHA-256 — HS256, shared secret) embedding `tenant_id` + `scope_roots[]` (ADR-014). RSA Signature with SHA-256 (RS256) + Vault Public Key Infrastructure (PKI) deferred to Sprint 9+.
- [x] Endpoints (updated in [openapi/auth-service.yaml](../contracts/openapi/auth-service.yaml)): `POST /token` · `GET /me` · `POST /users` · `POST /users/{id}/grants`.
- [x] Emits `auth.user.events.v1` on user provisioning + grant changes.

### gateway-service
- [x] JWT validation via shared HS256 secret (JSON Web Key Set — JWKS-based RS256 deferred to Sprint 9+).
- [x] Propagates `X-Tenant-Id` (and `X-User-Id`) header downstream from validated claim.
- [x] Routes for `auth-service` (`/api/auth/**`) and `organization-service` (`/api/org/**`) defined programmatically in [RouteConfig](../../gateway-service/src/main/java/rw/equitrack/gateway/config/RouteConfig.java) for cross-version stability.

### asset-management-ui
- [x] Dev-mode login → calls `/api/auth/token` and stores EquiTrack JWT in localStorage.
- [x] Org tree view (recursive native template; ng-zorro deferred — not on the critical path).
- [x] User provisioning form per selected node.
- [x] Hypertext Transfer Protocol (HTTP) interceptor adds `Authorization: Bearer` to all `/api/**` requests except `/token`.
- [x] `authGuard` redirects unauthenticated users to `/login`.

### Tests (mandatory)
- [x] **Cross-tenant query isolation** — `OrgHierarchyTests.cross_tenant_filter_hides_other_tenants_data`.
- [x] **ltree subtree query** — `OrgHierarchyTests.ltree_subtree_query_returns_only_descendants`.
- [x] **Atomic move** — `OrgHierarchyTests.move_subtree_rewrites_all_descendant_paths_atomically`.
- [x] **Scope-root enforcement** — `AuthFlowTests.scope_root_enforcement_rejects_out_of_scope_path` (cascading-RBAC pure function).
- [x] **Gateway JWT** — `GatewayJwtTests` (401 on missing/invalid token, `X-Tenant-Id` propagated on valid).

### Demo script
- [x] [technical-docs/demos/sprint-1-demo.md](demos/sprint-1-demo.md) — seed two tenants, mint two tokens, browser side-by-side comparison, cross-tenant curl gate.

---

## Sprint 2 — Asset Templates + Registration

**Goal:** Tenant admin publishes a "Vehicle" template; field officer registers a vehicle against an org_node.

- [ ] `asset-core-service` V2 migration: `asset_template` (versioned JSON Binary (JSONB) schema, ADR-013), `asset` (JSONB attributes, lifecycle = Draft|Registered, Foreign Key (FK) to org_node).
- [ ] Entities, repositories with tenant filter.
- [ ] Endpoints: template publish, asset create/list/get. Update [openapi/asset-core-service.yaml](../contracts/openapi/asset-core-service.yaml).
- [ ] JSON Schema validator wired (`networknt/json-schema-validator`).
- [ ] UI: raw-JSON template editor; dynamic form from active template; asset registration form.
- [ ] Tests: schema validation rejects bad payloads; assets cannot reference cross-tenant org_node.

---

## Sprint 3 — Asset Lifecycle + Custody + Audit Trail

- [ ] Full state machine: Draft → Registered → InService → Disposed/WrittenOff.
- [ ] `custody` table — single-custodian invariant.
- [ ] Transfer endpoint (no two-party ack yet).
- [ ] Direct Kafka producer → `asset.lifecycle.events.v1`.
- [ ] `asset-audit-service`: consume Kafka → MongoDB; expose audit query API.
- [ ] UI: lifecycle action buttons; transfer form; audit timeline.
- [ ] Tests: state-machine guard tests; event published on every transition; audit consumer idempotency.

---

## Sprint 4 — Depreciation Engine (straight-line only)

- [ ] `depreciation_run`, `depreciation_line` tables.
- [ ] Straight-line method; inputs snapshotted for reproducibility.
- [ ] On-demand trigger endpoint.
- [ ] UI: trigger run, view results per asset.
- [ ] Test: same inputs → identical run id checksum (reproducibility).

---

## Sprint 5 — Two-Party Custody Transfer + PostgreSQL Geographic Information System extension (PostGIS)

- [ ] Threshold-based two-party acknowledgement (product-spec §6.4).
- [ ] PostGIS on `org_node.boundary` + `asset.location_point`.
- [ ] "Assets within boundary" query.
- [ ] UI: acceptance inbox; map view.

---

## Sprint 6 — Offline Sync

- [ ] Per-device Lamport `op_id` (ADR-016).
- [ ] Sync push/pull endpoints; Last-Writer-Wins (LWW) conflict resolution; audit-ledger fallback.
- [ ] UI: Progressive Web Application (PWA) offline cache + sync queue.

---

## Sprint 7 — Remaining Depreciation Methods + International Financial Reporting Standards / International Public Sector Accounting Standards (IFRS/IPSAS) Export

- [ ] Declining balance, units-of-production, sum-of-years'-digits.
- [ ] Compliance export (Comma-Separated Values / Portable Document Format — CSV/PDF) in `asset-audit-service`.

---

## Sprint 8 — MinIO File Attachments

- [ ] Vault-issued short-lived S3 creds; bucket-per-service (ADR-018).
- [ ] Pre-signed Uniform Resource Locator (URL) endpoint.
- [ ] UI: photo upload on asset registration + custody transfer.

---

## Sprint 9+ — Hardening

- [ ] Merkle-root daily anchoring of audit ledger.
- [ ] Transactional outbox + Debezium Change Data Capture (CDC) (replace direct Kafka producer — ADR-006).
- [ ] Schema Registry adoption (ADR-010).
- [ ] Rate limiting in gateway.
- [ ] Internationalization (i18n) (3 locales: en, fr, rw).
- [~] Production compose overrides (`docker-compose.prod.yml`) with resource limits, healthchecks, and `restart: unless-stopped`; Software Bill of Materials (SBOM) generation on image build; OpenTelemetry agent wiring (ADR-009).

---

## Out of scope (deferred beyond this plan)

Cluster-per-tenant deployments · native mobile clients · multi-region active-active · operational Business Intelligence (BI) dashboards. *(v3 per product-spec §15.)*

---

## How to update this file

1. At sprint kick-off, flip the current sprint's tasks from `[ ]` → `[~]` as work starts; `[!]` if blocked (add a one-line reason inline).
2. Each task: only flip to `[x]` once **all** Definition of Done (DoD) bullets above are met (migration + entity + endpoint + OpenAPI + tests + UI + manifests + demo).
3. At sprint close, add a `**Window:** YYYY-MM-DD → YYYY-MM-DD. **Outcome:** …` line under the sprint heading (mirroring Sprint 0).
4. If scope changes mid-sprint, add a `> Scope change YYYY-MM-DD: …` note under the affected sprint — do not silently rewrite history.
5. New sprints / re-prioritisation belong here first; only update the underlying plan file at `~/.claude/plans/...` if the strategic approach changes.
