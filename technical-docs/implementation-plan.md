# EquiTrack Implementation Plan & Progress Tracker

> Living document. Update at the end of every sprint (and on any mid-sprint scope change). Source of the agile roadmap is the approved plan at `~/.claude/plans/first-resolve-the-gaps-unified-deer.md`; that file is the *why*, this one is the *what's done / what's next*.

**Cadence:** 2-week sprints. Every sprint ends with a deployable, demoable slice.
**Definition of Done (per feature):** Flyway migration · JPA entity + `@Filter("tenantFilter")` · REST controller + OpenAPI updated · integration test (happy path + cross-tenant isolation + auth scope) · UI verified in browser against `docker compose up` · Kustomize manifests updated · demo recorded · product-spec acceptance criteria ticked.

---

## Status legend

`[x]` done · `[~]` in progress · `[ ]` not started · `[!]` blocked (note reason)

---

## Sprint 0 — Gap Resolution (foundation, no user-facing features)

**Window:** completed 2026-05-22. **Outcome:** all foundational gaps closed; reactor builds green.

- [x] Scaffold `organization-service` module (pom, app class, bootstrap.yml, application.yml on port 18085, schema `organization`, test) — registered in root [pom.xml](../pom.xml).
- [x] Replace placeholder [schema.sql](schema.sql) with per-service Flyway `V1` migrations:
  - [x] [organization-service V1](../organization-service/src/main/resources/db/migration/V1__init_tenant_and_hierarchy.sql) — `tenant`, `org_tier` (ADR-019), `org_node` with ltree + GIST index.
  - [x] [auth-service V1](../auth-service/src/main/resources/db/migration/V1__init_identity_and_rbac.sql) — `app_user`, `role`, `user_role_scope` (ltree `scope_root` for ADR-014).
  - [x] [asset-core-service V1](../asset-core-service/src/main/resources/db/migration/V1__baseline.sql) — extension baseline only.
  - [x] [depreciation-engine V1](../depreciation-engine/src/main/resources/db/migration/V1__baseline.sql) — extension baseline only.
- [x] Add MinIO (ADR-018) to [docker-compose.yml](../docker-compose.yml) and [deploy/k8s/base/infra/minio.yaml](../deploy/k8s/base/infra/minio.yaml). Keycloak also added to compose.
- [x] Establish [technical-docs/contracts/openapi/](contracts/openapi/) — one stub per service.
- [x] Establish [technical-docs/contracts/events/](contracts/events/) — JSON Schemas for `asset.lifecycle.events.v1`, `organization.events.v1`, `auth.user.events.v1`.
- [x] Add `shared-domain` Maven module — [BaseEntity](../shared-domain/src/main/java/rw/equitrack/shared/domain/BaseEntity.java), [TenantAwareEntity](../shared-domain/src/main/java/rw/equitrack/shared/domain/TenantAwareEntity.java) (with `@FilterDef("tenantFilter")`), [TenantContext](../shared-domain/src/main/java/rw/equitrack/shared/tenant/TenantContext.java).
- [x] CI no-zero-tests gate in [monorepo-ci-pipeline.yml](../.github/workflows/monorepo-ci-pipeline.yml); new path filters + matrix entries for `organization-service` and `shared-domain`.
- [x] Backfill ADRs [001](adr/ADR-001-database-per-service.md)–[011](adr/ADR-011-signed-images.md); index updated.
- [x] Side-effect fix: add per-service `src/test/resources/{application,bootstrap}.yml` disabling Consul/Vault so `contextLoads` runs without external infra. **All 9 reactor modules build green.**

**Verification recorded:** `docker compose config -q` ✓ · `mvn verify` ✓ (6 tests passed) · `ng build` ✓ · all V1 migrations applied against Postgres 17 ✓.

---

## Sprint 1 — Auth + Org Hierarchy Browse  *(first releasable slice)*

**Goal:** A tenant admin logs in via OIDC, sees their org tree, and adds/edits users. Cross-tenant isolation proven.

### organization-service
- [ ] JPA entities: `Tenant`, `OrgTier`, `OrgNode` (extends `TenantAwareEntity` where applicable).
- [ ] Repositories with `@Filter("tenantFilter")` activated by `TenantContext`.
- [ ] Endpoints (update [openapi/organization-service.yaml](contracts/openapi/organization-service.yaml)):
  - [ ] `POST /tenants` · `GET /tenants/{id}`
  - [ ] `POST /tenants/{id}/tiers` (configure tier definitions per ADR-019)
  - [ ] `POST /org-nodes` (create child under parent; computes ltree path)
  - [ ] `PATCH /org-nodes/{id}/move` (rewrite descendant subtree atomically per ADR-012)
  - [ ] `GET /org-nodes?root={path}` (subtree query using ltree `<@`)
- [ ] Emit `organization.events.v1` on tenant/tier/node mutations (direct Kafka producer; outbox in Sprint 9).

### auth-service
- [ ] Keycloak realm + client config (committed under `deploy/keycloak/realm-export.json`).
- [ ] JPA entities: `AppUser`, `Role`, `UserRoleScope`.
- [ ] JWT issuance: exchange Keycloak token → EquiTrack JWT embedding `tenant_id` + `scope_roots[]` (ADR-014).
- [ ] Endpoints (update [openapi/auth-service.yaml](contracts/openapi/auth-service.yaml)):
  - [ ] `POST /token` · `GET /me`
  - [ ] `POST /users` · `POST /users/{id}/grants`
- [ ] Emit `auth.user.events.v1` on provision/grant changes.

### gateway-service
- [ ] JWT validation via Keycloak JWKS (cached).
- [ ] Propagate `X-Tenant-Id` header downstream from validated claim.
- [ ] Routes for `auth-service` and `organization-service`.

### asset-management-ui
- [ ] OIDC PKCE login flow.
- [ ] Org tree view (ng-zorro or PrimeNG tree component).
- [ ] User list per node + add/edit user form.

### Tests (mandatory)
- [ ] Cross-tenant query isolation test — tenant A token MUST NOT see tenant B's nodes. **Critical.**
- [ ] ltree subtree query test (`@>` / `<@`).
- [ ] JWT scope_root check test (user with grant on `rw.kigali` cannot read `rw.huye`).

### Demo script
- [ ] Seed two tenants via SQL → log in as each → confirm each sees only their tree.

---

## Sprint 2 — Asset Templates + Registration

**Goal:** Tenant admin publishes a "Vehicle" template; field officer registers a vehicle against an org_node.

- [ ] `asset-core-service` V2 migration: `asset_template` (versioned JSONB schema, ADR-013), `asset` (JSONB attributes, lifecycle = Draft|Registered, FK to org_node).
- [ ] Entities, repositories with tenant filter.
- [ ] Endpoints: template publish, asset create/list/get. Update [openapi/asset-core-service.yaml](contracts/openapi/asset-core-service.yaml).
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

## Sprint 5 — Two-Party Custody Transfer + PostGIS

- [ ] Threshold-based two-party acknowledgement (product-spec §6.4).
- [ ] PostGIS on `org_node.boundary` + `asset.location_point`.
- [ ] "Assets within boundary" query.
- [ ] UI: acceptance inbox; map view.

---

## Sprint 6 — Offline Sync

- [ ] Per-device Lamport `op_id` (ADR-016).
- [ ] Sync push/pull endpoints; LWW conflict resolution; audit-ledger fallback.
- [ ] UI: PWA offline cache + sync queue.

---

## Sprint 7 — Remaining Depreciation Methods + IFRS/IPSAS Export

- [ ] Declining balance, units-of-production, sum-of-years'-digits.
- [ ] Compliance export (CSV/PDF) in `asset-audit-service`.

---

## Sprint 8 — MinIO File Attachments

- [ ] Vault-issued short-lived S3 creds; bucket-per-service (ADR-018).
- [ ] Pre-signed URL endpoint.
- [ ] UI: photo upload on asset registration + custody transfer.

---

## Sprint 9+ — Hardening

- [ ] Merkle-root daily anchoring of audit ledger.
- [ ] Transactional outbox + Debezium CDC (replace direct Kafka producer — ADR-006).
- [ ] Schema Registry adoption (ADR-010).
- [ ] Rate limiting in gateway.
- [ ] i18n (3 locales: en, fr, rw).
- [ ] HPA tuning; Argo CD bootstrap (ADR-004); cosign/SBOM admission (ADR-011); Istio strict mTLS (ADR-008); OpenTelemetry agent (ADR-009).

---

## Out of scope (deferred beyond this plan)

Cluster-per-tenant deployments · native mobile clients · multi-region active-active · operational BI dashboards. *(v3 per product-spec §15.)*

---

## How to update this file

1. At sprint kick-off, flip the current sprint's tasks from `[ ]` → `[~]` as work starts; `[!]` if blocked (add a one-line reason inline).
2. Each task: only flip to `[x]` once **all** DoD bullets above are met (migration + entity + endpoint + OpenAPI + tests + UI + manifests + demo).
3. At sprint close, add a `**Window:** YYYY-MM-DD → YYYY-MM-DD. **Outcome:** …` line under the sprint heading (mirroring Sprint 0).
4. If scope changes mid-sprint, add a `> Scope change YYYY-MM-DD: …` note under the affected sprint — do not silently rewrite history.
5. New sprints / re-prioritisation belong here first; only update the underlying plan file at `~/.claude/plans/...` if the strategic approach changes.
