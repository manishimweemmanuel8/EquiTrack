# EquiTrack — Product Specification


| Field         | Value                                                                                                                                                          |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Document      | Product Specification                                                                                                                                          |
| Status        | DRAFT                                                                                                                                                          |
| Owner         | Product & Domain                                                                                                                                               |
| Last reviewed | 2026-05-22                                                                                                                                                     |
| Related docs  | [architecture-blueprint.md](../architecture/blueprint.md), [hierarchy-and-multitenancy.md](../architecture/multitenancy.md), [schema.sql](../architecture/schema.sql), [adr/](../adr/) |


---

## 1. Context & Product Vision

EquiTrack is a fixed-asset lifecycle and depreciation platform whose product thesis is **independent auditability**: every state change to a physical asset — acquisition, custody transfer, revaluation, depreciation, disposal — is captured as an immutable, replayable event traceable to a named individual, a place in the organisational tree, and a moment in time. The platform serves three market segments under a single deployment: Rwandan public-sector ministries (MINAGRI, MINALOC, …) reporting against **International Public Sector Accounting Standards (IPSAS)**; international Non-Governmental Organizations (NGOs) (UN agencies, IFAD, …) reporting against donor grants and **International Financial Reporting Standards (IFRS)**; and private corporates (MTN, Airtel, Bralirwa, …) reporting against statutory accounts and internal audit.

This document is the product source-of-truth: **what** EquiTrack must do, for **whom**, and **under what rules**. It deliberately stops at the boundary defined by [architecture-blueprint.md §1](../architecture/blueprint.md): software architecture, runtime topology, and operational concerns live there, and are referenced — not restated — here. Multi-tenant hierarchy, dynamic asset schemas, Role-Based Access Control (RBAC) scoping, geospatial, object storage, and the offline-sync contract live in [hierarchy-and-multitenancy.md](../architecture/multitenancy.md) and are likewise referenced.

**Audience.** Product managers, finance officers, auditors, tenant administrators, backend and frontend engineers, QA, and customer-success staff onboarding a new tenant.

**Status legend.** As in [architecture-blueprint.md §4](../architecture/blueprint.md): `IMPLEMENTED` / `SCAFFOLDED` / `PLANNED`. Everything below is `PLANNED` for v2 unless tagged otherwise.

---

## 2. Goals & Non-Goals

### 2.1 Product Goals


| #   | Goal                                                                                                        | Measurable signal                                                                                |
| --- | ----------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------ |
| P1  | Every custody change is traceable to a named individual and a node in the org tree within 1 click.          | Audit drill-down from asset → event → actor + scope reachable in ≤ 1 navigation step.            |
| P2  | Tenants self-configure hierarchy depth and tier names without code change.                                  | Onboarding a tenant with N tiers (3 ≤ N ≤ 12) requires only `org_tier` rows (no deploy).         |
| P3  | Tenants self-define asset shapes via versioned JavaScript Object Notation (JSON) Schema templates.          | A new asset class can be authored, published, and registered against — no service redeploy.      |
| P4  | Periodic depreciation runs are **reproducible**: re-running with identical inputs yields identical outputs. | Golden-file test passes across releases; auditors can replay any historic run bit-for-bit.       |
| P5  | A field officer can register assets and transfer custody offline and reconcile on reconnect.                | Push/pull round-trip succeeds with zero data loss for batches ≤ 500 ops/device.                  |
| P6  | Auditor-grade compliance exports (IFRS / IPSAS disclosures, asset register, custody ledger) are one-click.  | Each named report in §10 generates within its target Service Level Agreement (SLA) from the User Interface (UI). |
| P7  | Cross-tenant data leakage is structurally impossible.                                                       | Cross-tenant query in any service returns zero rows in integration tests; alarmed in production. |
| P8  | The product is usable in English, French, and Kinyarwanda.                                                  | All operator-facing strings localised; date / number / currency formats per locale.              |


### 2.2 Non-Goals (v2)

- Real-time streaming analytics or BI dashboards beyond operational KPIs.
- Self-service tenant onboarding — tenants are admin-provisioned.
- Native mobile clients — the sync contract is fixed ([hierarchy-and-multitenancy.md §8](../architecture/multitenancy.md#8-offline-first-sync-api)) but no first-party app ships in v2.
- Edge / air-gapped on-premise deployments.
- Marketplace of community asset templates (deferred to v3).

---

## 3. Persons & Roles

The four engineering roles named in [architecture-blueprint.md §7.1](../architecture/blueprint.md) are the **technical** role set; below is the product person view. Each person maps to one or more roles plus a **scope** — a node in the org tree under which their role applies (cascading per [hierarchy-and-multitenancy.md §5](../architecture/multitenancy.md#5-cascading-rbac)).


| Person            | Role(s)                       | Typical scope                  | Primary daily task                                              | Success metric                                |
| ----------------- | ----------------------------- | ------------------------------ | --------------------------------------------------------------- | --------------------------------------------- |
| Platform Admin    | `ADMIN`                       | Cross-tenant (platform)        | Provision tenants, configure feature flags, observe SLOs        | Time-to-onboard a new tenant ≤ 1 day          |
| Org Administrator | `ADMIN`                       | Tenant root                    | Define tiers, publish templates, assign users to scopes         | Tenant configuration drift = 0                |
| Asset Custodian   | `CUSTODIAN`                   | Sector / Branch / Site subtree | Register assets, accept/initiate custody transfers, log moves   | Inventory match rate ≥ 99 %                   |
| Finance Officer   | `FINANCE_OFFICER`             | Tenant root or finance subtree | Configure depreciation policy, run valuations, export reports   | Monthly close completes within window         |
| Auditor           | `AUDITOR`                     | Read-only on assigned subtree  | Review trail, run compliance exports, sign off on closes        | Audit findings closed within statutory window |
| Field Officer     | `CUSTODIAN` (offline-enabled) | Cell / Village or Retail Point | Register/move assets offline, capture photos, sync on reconnect | Sync success rate ≥ 99.5 %                    |


`FINANCE_OFFICER` is added in v2 (the four-role table in architecture §7.1 collapsed it under `ADMIN`); ADR seed FO-001 in §15.

---

## 4. Domain Glossary


| Term                 | Definition                                                                                                                                     |
| -------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| **Tenant**           | An isolated customer organisation; top-level `tenant_id` per [hierarchy-and-multitenancy.md §2](../architecture/multitenancy.md#2-tenant-model). |
| **Tier**             | A configured level in a tenant's hierarchy (`org_tier`). Variable depth per tenant.                                                            |
| **Org Node**         | A concrete entity at some tier (e.g. *Gasabo District*, *MTN Kigali Branch*); row in `org_node`.                                               |
| **Asset Template**   | A tenant-owned, versioned JSON Schema describing the attribute shape of one asset class.                                                       |
| **Asset**            | A physical or intangible item under management; row in `asset` with `attributes` validated against its pinned template version.                |
| **Custody**          | The current `(asset, custodian, org_node, since_ts)` binding; exactly one active per asset.                                                    |
| **Custody Transfer** | An atomic change of custody producing a single audit event and (above a tenant-defined value threshold) a two-party acknowledgement.           |
| **Depreciation Run** | A batch (scheduled or on-demand) that computes new book values across in-scope assets and emits `DepreciationRunCompleted`.                    |
| **Audit Event**      | An append-only, schema-registered record of any state change, written to MongoDB via Kafka.                                                    |
| **Disposal**         | The terminal lifecycle transition (sale, donation, write-off, scrap) requiring finance approval above threshold.                               |
| **Scope**            | A label tree (`ltree`) subtree path embedded in a user's JSON Web Token (JWT), defining which org nodes their role applies to (cascades to descendants). |


---

## 5. Asset Lifecycle

```mermaid
stateDiagram-v2
  [*] --> Draft
  Draft --> Registered: register (custodian)
  Registered --> InService: commission
  InService --> InTransit: initiate transfer
  InTransit --> InService: accept transfer
  InTransit --> InService: cancel transfer
  InService --> UnderMaintenance: flag maintenance
  UnderMaintenance --> InService: complete maintenance
  InService --> Disposed: dispose (finance approval)
  InService --> WrittenOff: write off (finance approval)
  Disposed --> [*]
  WrittenOff --> [*]
```



Each transition is bound to:


| Transition             | Trigger role                 | Required inputs                                | Event emitted (topic `asset.lifecycle.events`) | Audited fields                          |
| ---------------------- | ---------------------------- | ---------------------------------------------- | ---------------------------------------------- | --------------------------------------- |
| `register`             | Custodian                    | Template + attributes; org_node; photos        | `AssetCreated`                                 | Full attributes, location, custodian    |
| `commission`           | Custodian or Finance         | In-service date, opening book value, policy id | `AssetCommissioned`                            | Policy id, opening value, fiscal period |
| `initiate transfer`    | Source custodian             | Target org_node, target custodian (or pool)    | `AssetTransferInitiated`                       | Source/target tuple, reason code        |
| `accept transfer`      | Target custodian             | Acknowledgement; condition note                | `AssetTransferred`                             | New custody binding, condition delta    |
| `flag maintenance`     | Custodian                    | Reason, expected return                        | `AssetMaintenanceStarted`                      | Reason, vendor, expected return         |
| `complete maintenance` | Custodian                    | Cost, parts replaced                           | `AssetMaintenanceCompleted`                    | Cost capitalised vs. expensed           |
| `dispose`              | Finance Officer (+ approval) | Method (sale/donation/scrap), proceeds         | `AssetDisposed`                                | Disposal method, proceeds, residual     |
| `write off`            | Finance Officer (+ approval) | Reason (lost/damaged/obsolete)                 | `AssetWrittenOff`                              | Reason, residual carrying amount        |


Event payload schemas are governed by the Schema Registry per [architecture-blueprint.md §6.4](../architecture/blueprint.md#64-asynchronous-integration--kafka-event-backbone). Audit immutability guarantees per [architecture-blueprint.md §7.1](../architecture/blueprint.md#71-security--compliance).

---

## 6. Core User Journeys

### 6.1 Tenant onboarding & tier configuration

**Actors.** Platform Admin, Org Administrator. **Preconditions.** Customer contract signed; Identity Provider (IdP) federation arranged.

1. Platform Admin creates the tenant (sector tag: `PUBLIC` / `NGO` / `PRIVATE`).
2. Org Administrator (or Platform Admin on their behalf) defines `org_tier` rows: `(level, code, display_name, allow_skip)` for L1..LN — see canonical examples in [hierarchy-and-multitenancy.md §3.4](../architecture/multitenancy.md#34-three-tenants-three-depths-one-schema).
3. Org Administrator publishes the tier set; emits `OrgTierPublished`. Tiers are now visible in the UI as the only valid choices for `org_node.tier_level`.
4. Org Administrator imports or hand-builds the node tree (CSV import for bulk; UI tree builder for hand edits). Each `OrgNodeCreated` is audited.
5. Org Administrator assigns roles: `(user_id, role, scope_node_id)` tuples.

**Acceptance.** A tenant with 6 tiers and 1 000 nodes is onboardable end-to-end in under 1 day. Tier changes after assets exist require migration approval (§9).

### 6.2 Asset template authoring & publication

```mermaid
sequenceDiagram
  participant A as Org Admin
  participant UI
  participant ORG as organization-service
  participant DB as organization-db
  A->>UI: edit JSON Schema for "NETWORK_TOWER" v2
  UI->>ORG: POST /templates (draft)
  ORG->>DB: insert asset_template (status=draft)
  A->>UI: validate against sample payloads
  UI->>ORG: POST /templates/{id}/publish
  ORG->>DB: set published_at, bump version
  ORG-->>Kafka: AssetTemplatePublished
```



Once published, a template version is immutable; subsequent edits create version N+1. In-flight assets remain pinned to their original version (§9).

### 6.3 Asset registration & tagging

1. Custodian selects asset class → loads the published template's JSON Schema.
2. UI renders form dynamically from the schema; custodian fills attributes.
3. Custodian attaches photos via the pre-signed-URL flow in [hierarchy-and-multitenancy.md §7](../architecture/multitenancy.md#7-object-storage--minio) — bytes go direct to object storage.
4. On submit, `asset-core-service` validates attributes against the pinned template version and persists; emits `AssetCreated`.
5. UI prints a tag (QR + human-readable id) for physical labelling.

### 6.4 Custody transfer

```mermaid
sequenceDiagram
  participant S as Source Custodian
  participant UI
  participant CORE as asset-core-service
  participant T as Target Custodian
  S->>UI: initiate transfer (asset, target node, target user)
  UI->>CORE: POST /assets/{id}/transfers
  CORE-->>Kafka: AssetTransferInitiated
  CORE-->>T: notification (in-app + email)
  T->>UI: accept + condition note
  UI->>CORE: POST /transfers/{tid}/accept
  CORE-->>Kafka: AssetTransferred
```



Below a tenant-configured value threshold, transfers can auto-complete without target acknowledgement (audited as such). Above threshold, target acknowledgement is mandatory; an unaccepted transfer expires after 14 days (configurable) and emits `AssetTransferCancelled`.

### 6.5 Depreciation runs

- **Scheduled.** Monthly batch on the `depreciation-engine` container (host cron + `docker compose exec`, or Spring `@Scheduled` inside the service) computes new book values for in-scope assets per their pinned policy. See [architecture-blueprint.md §6.2.4](../architecture/blueprint.md).
- **On-demand.** Finance Officer triggers a run for a date range and scope (e.g. one subtree, one asset class) — used for ad-hoc closing, audits, and what-if analysis.
- Inputs (asset state, policy table, fiscal calendar) are snapshotted into the run record so re-running with the same `runId` returns identical output (Goal **P4**).

### 6.6 Audit trail review & compliance export

Auditor browses by asset, by actor, by org subtree, by time range. Every result row carries `event_id`, `trace_id`, `actor`, `tenant_id`, `org_node_path`, `before` / `after` payloads. Compliance exports listed in §10 are one-click and stream from `asset-audit-service`.

### 6.7 Disposal / write-off

1. Finance Officer initiates disposal (method, proceeds estimate, justification).
2. If proceeds × discount > threshold or method = write-off, a second Finance Officer (or Org Admin) must approve. Approval emits `DisposalApproved`.
3. On approval, asset transitions to `Disposed` / `WrittenOff`; book value zeroed; final `AssetDisposed` / `AssetWrittenOff` event emitted; report row appears on the next disposal schedule.

### 6.8 Offline field-officer sync

Contract defined in [hierarchy-and-multitenancy.md §8](../architecture/multitenancy.md#8-offline-first-sync-api). Product expectations:

- A field officer can register up to 500 assets and 500 custody changes per device per day offline.
- `POST /sync/push` is idempotent per `(client_id, op_id)`; retries are safe.
- Conflicts resolve last-writer-wins by server timestamp; overwritten values remain queryable through the audit ledger.

---

## 7. Functional Requirements

Each FR has: id, statement, related ADRs, status.

### Identity (FR-IDN-xxx)


| Id         | Requirement                                                                                                | ADR(s)  | Status    |
| ---------- | ---------------------------------------------------------------------------------------------------------- | ------- | --------- |
| FR-IDN-001 | Users authenticate via the tenant's IdP over OpenID Connect (OIDC); EquiTrack does not store passwords for federated users. | Architectural Decision Record (ADR)-007 | `PLANNED` |
| FR-IDN-002 | JWTs carry `tid`, `roles`, and `scopes` (ltree paths) and are re-validated at every backend service.       | ADR-007 | `PLANNED` |
| FR-IDN-003 | Role assignments are `(user, role, scope_node)` tuples; revocation propagates within token Time To Live (TTL) (≤ 15 min). | ADR-014 | `PLANNED` |


### Hierarchy (FR-HIE-xxx)


| Id         | Requirement                                                                                                  | ADR(s)  | Status    |
| ---------- | ------------------------------------------------------------------------------------------------------------ | ------- | --------- |
| FR-HIE-001 | Each tenant declares 1..12 tiers in `org_tier`; depth is not hard-coded.                                     | ADR-019 | `PLANNED` |
| FR-HIE-002 | Org node moves preserve the materialized `path` and update all descendants atomically.                       | ADR-012 | `PLANNED` |
| FR-HIE-003 | Ragged trees are supported via `org_tier.allow_skip = true`.                                                 | ADR-019 | `PLANNED` |
| FR-HIE-004 | Admin-boundary polygons (`org_node.boundary`) and asset points (`asset.location`) are queryable via PostgreSQL Geographic Information System extension (PostGIS). | ADR-015 | `PLANNED` |


### Templates (FR-TPL-xxx)


| Id         | Requirement                                                                                               | ADR(s)  | Status    |
| ---------- | --------------------------------------------------------------------------------------------------------- | ------- | --------- |
| FR-TPL-001 | Templates are versioned JSON Schemas, unique per `(tenant_id, code, version)`.                            | ADR-013 | `PLANNED` |
| FR-TPL-002 | Once `published_at` is set, a template version is immutable; new edits bump version.                      | ADR-013 | `PLANNED` |
| FR-TPL-003 | Assets are pinned to the template version they were last written against; bulk re-pin requires migration. | ADR-013 | `PLANNED` |


### Assets, Custody, Depreciation, Audit, Reporting, Sync, Storage

Compressed for brevity — full IDs allocated in this scheme:

- **FR-AST-001..010** — registration, attribute validation, lifecycle transitions per §5, tagging, photo attachments.
- **FR-CUS-001..006** — single-custodian invariant, two-party acknowledgement above threshold, transfer expiry, custody history, pool custodians.
- **FR-DEP-001..010** — supported methods (straight-line, declining balance, units-of-production, sum-of-years'-digits), policy versioning, fiscal-year handling, mid-period proration, on-demand reproducibility.
- **FR-AUD-001..006** — append-only writes, time-travel queries, Merkle anchoring, export streaming, retention.
- **FR-RPT-001..008** — named reports per §10, formats, scheduled vs. on-demand, e-mail / SFTP delivery.
- **FR-SYN-001..006** — push/pull endpoints, idempotency, Last-Writer-Wins (LWW) conflict resolution, pending attachments reconciliation.
- **FR-STG-001..004** — pre-signed PUT/GET, per-bucket retention, Write Once Read Many (WORM) for audit anchors.

---

## 8. Business Rules & Policies

### 8.1 Depreciation

- **Methods supported.** Straight-line, declining balance (configurable rate), units-of-production, sum-of-years'-digits.
- **Policy table.** Keyed by `(tenant_id, asset_class, fiscal_year)`; pins useful life, residual %, method, rate. Policies are versioned; an active asset references a specific policy version.
- **Fiscal year.** Tenant-configured start month; multiple co-existing fiscal calendars supported (e.g. donor reporting vs. statutory).
- **Mid-period acquisitions.** Pro-rata by day count from `in_service_date`. Configurable to half-year convention for tenants that require it.
- **Re-runs.** A run snapshots its inputs; given the same `runId`, output is byte-identical (P4). Re-running for the same period overwrites prior outputs only after explicit approval and emits `DepreciationRunSuperseded`.

### 8.2 Custody

- **Single-custodian invariant.** At any instant, an asset has exactly one custody binding. Enforced by a unique partial index in `asset-core-db`.
- **Pool custodians.** An org node may act as the custodian (e.g. *Sector Office*) where a named individual is not yet assigned.
- **Two-party transfers.** Above a tenant-configured monetary or sensitivity threshold, the target must acknowledge; otherwise the source's initiation is sufficient.

### 8.3 Disposal & Write-off

- **Approval thresholds.** Tenant-configured per asset class. Default: any disposal with proceeds < 50 % of carrying amount requires a second approver.
- **Methods.** `SALE`, `DONATION`, `SCRAP`, `LOSS`, `OBSOLESCENCE`. Each routes to a different report row in §10.
- **Reversal.** Once `Disposed` / `WrittenOff`, reversal requires Platform Admin involvement and is itself audited as `AssetDisposalReversed`.

### 8.4 Revaluation

- Triggers: periodic (per tenant policy), event-based (major impairment, market revaluation), or auditor-requested.
- Requires Finance Officer + Auditor co-sign above threshold.
- Emits `AssetRevalued` with prior and new carrying amount.

---

## 9. Migrations of Tenant Configuration

Changing **tier definitions** or **template schemas** after assets exist is supported but gated:

- **Tier rename / display change** — free, audited.
- **Tier insertion / deletion** — requires migration plan: which existing nodes adopt the new level; auto-generated dry-run report; admin sign-off; emitted as `OrgTierMigrated`.
- **Template schema change (additive)** — new optional fields are free; assets see them after re-pin.
- **Template schema change (breaking)** — new version; old assets remain pinned; bulk re-pin job offered with field mapping rules.

---

## 10. Reporting & Compliance Outputs


| Report                   | Trigger               | Format          | Target SLA | Retention | Notes                                              |
| ------------------------ | --------------------- | --------------- | ---------- | --------- | -------------------------------------------------- |
| Asset Register           | On-demand             | XLSX, PDF       | ≤ 30 s     | 10 y      | Filtered by scope; signed PDF for auditor handover |
| Depreciation Schedule    | Monthly + on-demand   | XLSX, PDF, JSON | ≤ 60 s     | 10 y      | Per asset, per policy, per fiscal period           |
| Custody Ledger           | On-demand             | XLSX, PDF       | ≤ 30 s     | 10 y      | Full custody history per asset or per custodian    |
| Audit Trail Export       | On-demand             | NDJSON, CSV     | streaming  | 10 y      | Replayable; carries Merkle root for verification   |
| IPSAS Disclosure Pack    | Quarterly + on-demand | PDF             | ≤ 120 s    | statutory | Public-sector tenants                              |
| IFRS Note Pack           | Annual + on-demand    | PDF, XLSX       | ≤ 120 s    | statutory | Private/NGO tenants                                |
| Disposal Schedule        | Monthly + on-demand   | XLSX, PDF       | ≤ 30 s     | 10 y      | Grouped by method                                  |
| Inventory Reconciliation | On-demand             | XLSX            | ≤ 60 s     | 10 y      | Compare physical count against ledger              |


Delivery channels: in-app download, e-mail, SFTP push (configured per tenant).

---

## 11. Multi-Tenant Product Behaviour

What is **tenant-configurable** (no deploy):

- Hierarchy depth, tier codes, tier display names, ragged-tree allowance.
- Asset templates (JSON Schemas) per asset class.
- Depreciation policies per `(asset_class, fiscal_year)`.
- Fiscal year start month, additional fiscal calendars.
- Functional currency and reporting currencies; FX source.
- Custody-transfer and disposal approval thresholds.
- Branding (logo, primary colour) on PDF exports and the UI shell.
- Locale defaults (en / fr / rw) and time zone.
- Report delivery channels (e-mail / SFTP / in-app only).
- Notification preferences per role.

What is **platform-fixed** (requires a platform release):

- The lifecycle state machine (§5).
- The role catalogue (six roles in §3).
- The set of supported depreciation methods (extending it requires engine work).
- The event topic schemas (governed by Schema Registry).
- The audit-immutability guarantee.

**Worked example.** A single deployment simultaneously runs:


| Tenant     | Sector  | Tiers | Currency | Fiscal start | Templates                          |
| ---------- | ------- | ----- | -------- | ------------ | ---------------------------------- |
| MINAGRI    | PUBLIC  | 6     | RWF      | July         | `LIVESTOCK`, `VEHICLE`, `BUILDING` |
| MTN Rwanda | PRIVATE | 3     | RWF      | January      | `NETWORK_TOWER`, `RETAIL_DEVICE`   |
| UN IFAD RW | NGO     | 5     | USD      | January      | `PROJECT_VEHICLE`, `IT_EQUIPMENT`  |


All share the same code; differences live entirely in tenant configuration.

---

## 12. Non-Functional Product Requirements


| Concern            | Target                                                                                                                               |
| ------------------ | ------------------------------------------------------------------------------------------------------------------------------------ |
| Usability          | Primary tasks (register, transfer, dispose) complete in ≤ 5 clicks from the dashboard.                                               |
| Accessibility      | Web Content Accessibility Guidelines (WCAG) 2.2 AA across the Single-Page Application (SPA); keyboard navigation, screen-reader labels, sufficient contrast. |
| Localisation       | English, French, Kinyarwanda; locale-correct date/number/currency formatting.                                                        |
| Performance        | Edge 95th percentile (p95) ≤ 300 ms reads, ≤ 800 ms writes (cross-ref [architecture-blueprint.md §7.2](../architecture/blueprint.md#72-reliability-sre)). |
| Availability       | Edge 99.99 % monthly per architecture §7.2; tenant-visible status page.                                                              |
| Data residency     | Per-tenant region pinning (single region in v2; multi-region active-active in v3, see ADR-018 open).                                 |
| Privacy            | Personally Identifiable Information (PII) fields encrypted at rest at the application layer; redacted in operational logs.           |
| Audit immutability | Daily Merkle-root anchor; tenant-visible verification utility.                                                                       |
| Recovery           | RTO 30 min, RPO 1 min for transactional stores; RPO 0 for the event backbone (architecture §7.2).                                    |


---

## 13. Application Programming Interface (API) Surface (Public Contract)

Versioned at the Uniform Resource Identifier (URI) (`/api/v1/...`). The gateway is the only externally reachable surface; per-service OpenAPI documents are the authoritative contract — this is the index.


| Domain       | Path prefix                       | Methods                         | Required role (any of)                    |
| ------------ | --------------------------------- | ------------------------------- | ----------------------------------------- |
| Auth         | `/api/v1/auth`                    | POST login, refresh             | (public)                                  |
| Tenants      | `/api/v1/tenants`                 | GET / POST / PATCH              | Platform Admin                            |
| Tiers        | `/api/v1/tiers`                   | GET / POST / PUT                | Org Admin                                 |
| Org Nodes    | `/api/v1/org-nodes`               | GET / POST / PATCH / move       | Org Admin (mut); any role (read in scope) |
| Templates    | `/api/v1/asset-templates`         | GET / POST / publish            | Org Admin                                 |
| Assets       | `/api/v1/assets`                  | GET / POST / PATCH              | Custodian (in scope); Auditor read-only   |
| Transfers    | `/api/v1/assets/{id}/transfers`   | POST initiate / accept / cancel | Custodian (source/target)                 |
| Depreciation | `/api/v1/depreciation/runs`       | GET / POST                      | Finance Officer; Auditor read-only        |
| Audit        | `/api/v1/audit/events`            | GET (filter, stream)            | Auditor; Org Admin                        |
| Reports      | `/api/v1/reports`                 | POST generate, GET download     | role-dependent per report (§10)           |
| Sync         | `/api/v1/sync/push`, `/sync/pull` | POST / GET                      | Custodian (offline-enabled)               |
| Attachments  | `/api/v1/assets/{id}/attachments` | POST init, commit               | Custodian                                 |


All write endpoints accept `Idempotency-Key`; long-running operations return `202` + a status URL.

---

## 14. Acceptance Criteria & Test Strategy

Per-journey acceptance checklists are exit criteria for each release.


| Area                         | Test family                                                       | Failure semantics                                                   |
| ---------------------------- | ----------------------------------------------------------------- | ------------------------------------------------------------------- |
| Tenant isolation             | Cross-tenant query integration tests                              | Any non-zero row → release blocker.                                 |
| Lifecycle transitions        | State-machine tests per §5                                        | Disallowed transition must return `409` and emit no event.          |
| Depreciation reproducibility | Golden-file tests per method/policy                               | Bit-level diff → release blocker (P4).                              |
| Audit replay                 | Replay a year of events → reconstructed state matches DB          | Mismatch → release blocker.                                         |
| Offline sync                 | 500-op batch push, conflict, pull                                 | Any data loss → release blocker.                                    |
| Tier migrations              | Insert/delete tier with assets present                            | Migration produces a complete dry-run; no partial state on failure. |
| Template versioning          | Old assets remain on old version after publish                    | Pinned version drift → release blocker.                             |
| RBAC scope enforcement       | Out-of-scope read attempts                                        | Must return `403`; no row leak in error payload.                    |
| Compliance exports           | Schema-valid IFRS/IPSAS packs                                     | Schema fail → release blocker.                                      |
| Accessibility                | Automated (axe) + manual screen-reader sweep on critical journeys | WCAG 2.2 AA violations → release blocker.                           |
| Localisation                 | All operator strings render under en/fr/rw with no truncation     | Untranslated keys → release blocker.                                |


---

## 15. Roadmap & Open Product Questions

### v2 scope (in-flight)

- Tenant model + row-level isolation (`tid` propagation)
- Variable-depth `org_tier` + `org_node`
- Dynamic asset templates (JSON Schema + JSON Binary — JSONB)
- Cascading RBAC + `FINANCE_OFFICER` role
- PostGIS for assets and admin boundaries
- MinIO platform object store + pre-signed-URL flow
- Offline sync API contract
- Depreciation engine with four methods + reproducibility
- IFRS + IPSAS disclosure packs
- Three-locale UI (en/fr/rw)

### v3 candidates

- Cluster-per-tenant / namespace-per-tenant for regulated workloads (currently open question #5 in architecture §9, partially closed).
- Native mobile clients (the contract is fixed; only the client app is missing).
- Multi-region active-active.
- Operational BI / analytics module.
- Marketplace of community-contributed asset templates.

### Open product questions

1. Billing model — per asset under management? per active user? per tenant flat? hybrid?
2. Two-person disposal approval — always required, or only above threshold? Tenant-configurable?
3. Currency conversion — daily ECB / central-bank rate, or tenant-provided?
4. Pool custodians — first-class concept, or modelled as a synthetic user per org node?
5. Asset photo retention — 5 years (current default) sufficient for IPSAS evidentiary requirements?

### New ADR seeds surfaced by this spec

- **ADR seed FO-001** — Introduce a dedicated `FINANCE_OFFICER` role (currently collapsed under `ADMIN` in architecture §7.1).
- **ADR seed DP-001** — Versioning model for depreciation policies (immutable on publish vs. mutable with audit trail).
- **ADR seed RP-001** — Report generation: synchronous in `asset-audit-service` vs. a dedicated reporting service / read-model.
- **ADR seed TM-001** — Tier-migration transactional model (atomic ltree rewrite vs. dual-write with cutover).

---

## 16. Appendix — Canonical Tenant Examples

For onboarding rehearsals, demos, and integration tests, three canonical tenants are kept as fixtures:


| Tenant                    | Sector  | Tiers | Example scope assignments                                                             |
| ------------------------- | ------- | ----- | ------------------------------------------------------------------------------------- |
| **MINAGRI (Rwanda gov.)** | PUBLIC  | 6     | Auditor at L1 sees all; Custodian at L4 *Nyamirambo Sector* sees its Cells & Villages |
| **MTN Rwanda**            | PRIVATE | 3     | Branch manager at L2 *Kigali Branch* sees only that branch's retail points            |
| **UN IFAD Rwanda**        | NGO     | 5     | Project officer at L4 *Grant 2026-A* sees only assets bound to that grant             |


Tier-name mapping per [hierarchy-and-multitenancy.md §3.5](../architecture/multitenancy.md#35-worked-example--sector-mapping).