# EquiTrack — Hierarchy & Multi-Tenancy

| Field         | Value                                                                       |
| ------------- | --------------------------------------------------------------------------- |
| Document      | Hierarchy & Multi-Tenancy Specification                                     |
| Status        | DRAFT                                                                       |
| Owner         | Platform Architecture                                                       |
| Last reviewed | 2026-05-22                                                                  |
| Related docs  | [architecture-blueprint.md](blueprint.md), [product-specification.md](../product/specification.md) |

---

## 1. Context & Goal

EquiTrack v1 was scoped single-tenant ([architecture-blueprint.md §3](blueprint.md)). To reach the broader market — Rwandan government from Ministry down to *Umudugudu*, international Non-Governmental Organizations (NGOs), and private corporates — the platform must decouple the **organisation structure (hierarchy)** from the **asset attributes** so that a single deployment can serve organisations whose shapes differ radically.

This document specifies six net-new capabilities introduced in v2:

1. Tenant isolation with row-level `tenant_id` propagation.
2. A **dynamic, per-tenant variable-depth** organisational tree.
3. Tenant-defined custom asset schemas (JavaScript Object Notation (JSON) Schema + JSON Binary (JSONB)).
4. Cascading Role-Based Access Control (RBAC) scoped by subtree.
5. Geospatial support (PostgreSQL Geographic Information System extension — PostGIS) for assets and admin boundaries.
6. Platform object storage (MinIO) for binary attachments and cold archive.
7. Offline-first sync Application Programming Interface (API) contract (mobile client is future work).

Status legend follows `architecture-blueprint.md §4`: `IMPLEMENTED` / `SCAFFOLDED` / `PLANNED`. Everything in this document is `PLANNED` unless tagged otherwise.

---

## 2. Tenant Model

`tenant_id` (Universally Unique Identifier — UUID) is the top-level isolation key for every row in every service database except `auth-db` global tables. It is propagated end-to-end:

- The user's JSON Web Token (JWT) carries a `tid` claim (issued by `auth-service`).
- `gateway-service` extracts `tid` from the verified token and injects an `X-Tenant-Id` header on the upstream request.
- Each backend service binds `tid` into a `TenantContext` request-scoped bean and every Java Persistence API (JPA) repository applies a Hibernate `@Filter` so cross-tenant rows are not returnable even by mistake.
- Kafka events carry `tenant_id` in the event envelope; consumers re-assert the filter on read.

**Isolation strategy.** Row-level isolation in shared databases for v2 — namespace-per-tenant or cluster-per-tenant is deferred to v3 for regulated deployments (closes `architecture-blueprint.md §9` open question #5). Trade-off: cheaper to operate and faster to onboard tenants; mitigates risk via mandatory filters, integration tests that simulate cross-tenant queries, and audit alarms on any query that returns mixed `tenant_id`.

```mermaid
sequenceDiagram
  participant U as User (browser)
  participant GW as gateway-service
  participant AUTH as auth-service
  participant CORE as asset-core-service
  participant DB as asset-core-db

  U->>GW: HTTPS request + Bearer JWT
  GW->>AUTH: verify token (JWKS, cached)
  AUTH-->>GW: claims { sub, tid, roles, scopes[] }
  GW->>CORE: forward + X-Tenant-Id: tid + X-Scope-Roots: [...]
  CORE->>CORE: bind TenantContext(tid)
  CORE->>DB: SELECT * FROM asset WHERE tenant_id = :tid AND path <@ ANY(:scopeRoots)
  DB-->>CORE: rows
  CORE-->>GW: 200 OK
  GW-->>U: 200 OK
```

---

## 3. Dynamic Node Tree — Variable Depth Per Tenant

### 3.1 Why variable depth

The Rwandan public sector needs **six** administrative tiers (National → Province → District → Sector → Cell → Village). MTN Rwanda needs **three** (Corporate → Branch → Retail Point). Airtel Africa might need **ten** (Group → Country → Region → Zone → Circle → Cluster → Town → Site → Tower → SIM-agent). Fixing depth in code would force every tenant into the same shape and block adoption outside Rwandan government — a non-starter for the platform's market thesis.

The platform therefore treats hierarchy depth and tier names as **configuration owned by the tenant**. Code never references a tier by fixed level number or literal name.

### 3.2 Schema

Three tables in `organization-db` (new — see [§6.2.7 of architecture-blueprint.md](blueprint.md)):

```text
tenant(id UUID PK, code TEXT UNIQUE, display_name TEXT, sector ENUM('PUBLIC','NGO','PRIVATE'), created_at)

org_tier(
  tenant_id UUID FK,
  level     INT,                  -- 1..N, dense per tenant
  code      TEXT,                 -- 'PROVINCE', 'COUNTRY_OFFICE', 'PLANT'
  display_name TEXT,              -- 'Intara', 'Country Office', 'Production Plant'
  allow_skip BOOLEAN DEFAULT false, -- ragged trees allowed
  PRIMARY KEY (tenant_id, level)
)

org_node(
  id UUID PK,
  tenant_id UUID FK,
  parent_id UUID FK NULL,         -- adjacency list
  tier_level INT,                 -- references org_tier.level
  code TEXT,
  display_name TEXT,
  path LTREE,                     -- materialized path: '1.4.27.408.2105.14820'
  boundary GEOGRAPHY(MultiPolygon,4326) NULL, -- PostGIS admin polygon
  centroid GEOGRAPHY(Point,4326) NULL,
  metadata JSONB DEFAULT '{}',
  created_at, updated_at
)
CREATE INDEX org_node_path_gist ON org_node USING GIST (path);
CREATE INDEX org_node_boundary_gist ON org_node USING GIST (boundary);
CREATE INDEX org_node_tenant ON org_node (tenant_id);
```

Ancestor/descendant queries are O(log n) via `ltree` (label tree):

```sql
-- all assets under Kigali Province for tenant T
SELECT a.* FROM asset a
JOIN org_node n ON a.org_node_id = n.id
WHERE a.tenant_id = :tid
  AND n.path <@ (SELECT path FROM org_node WHERE id = :kigaliId);
```

### 3.3 Entity diagram

```mermaid
erDiagram
  TENANT ||--o{ ORG_TIER : "defines"
  TENANT ||--o{ ORG_NODE : "owns"
  ORG_TIER ||--o{ ORG_NODE : "classifies"
  ORG_NODE ||--o{ ORG_NODE : "parent_of"
  ORG_NODE ||--o{ ASSET : "located_at"

  TENANT {
    uuid id PK
    text code
    text display_name
    enum sector
  }
  ORG_TIER {
    uuid tenant_id FK
    int level
    text code
    text display_name
    bool allow_skip
  }
  ORG_NODE {
    uuid id PK
    uuid tenant_id FK
    uuid parent_id FK
    int tier_level
    ltree path
    geography boundary
  }
```

### 3.4 Three tenants, three depths, one schema

```mermaid
flowchart TB
  subgraph MINAGRI["MINAGRI — Public, 6 tiers"]
    m1["L1 National (MINAGRI)"]
    m2["L2 Province"]
    m3["L3 District"]
    m4["L4 Sector"]
    m5["L5 Cell"]
    m6["L6 Village"]
    m1-->m2-->m3-->m4-->m5-->m6
  end

  subgraph MTN["MTN Rwanda — Private, 3 tiers"]
    t1["L1 Corporate HQ"]
    t2["L2 Branch"]
    t3["L3 Retail Point"]
    t1-->t2-->t3
  end

  subgraph AIRTEL["Airtel Africa — Private, 10 tiers"]
    a1["L1 Group"]
    a2["L2 Country"]
    a3["L3 Region"]
    a4["L4 Zone"]
    a5["L5 Circle"]
    a6["L6 Cluster"]
    a7["L7 Town"]
    a8["L8 Site"]
    a9["L9 Tower"]
    a10["L10 SIM-agent"]
    a1-->a2-->a3-->a4-->a5-->a6-->a7-->a8-->a9-->a10
  end
```

All three are stored in the same `org_node` table; the only difference is the rows each tenant has in `org_tier`.

### 3.5 Worked example — sector mapping

The user's brief table, used as one canonical example for the public/NGO/private mapping:

| Tier Level | Public Sector (Rwanda Government)        | NGO Sector (e.g., UN / IFAD)        | Private Sector (e.g., Bralirwa / MTN)         |
| ---------- | ---------------------------------------- | ----------------------------------- | --------------------------------------------- |
| L1         | National / Ministry (MINAGRI, MINALOC)   | Global HQ / Regional Bureau         | Corporate Headquarters / Group                |
| L2         | Province / City of Kigali (5)            | Country Office (Rwanda)             | Production Plant / Commercial Unit            |
| L3         | District (*Akarere* — 30)                | Program / Strategic Priority        | Department (e.g., Supply Chain, Sales)        |
| L4         | Sector (*Umurenge* — 416)                | Project / Grant Code                | Distribution Center / Branch                  |
| L5         | Cell (*Akagali* — 2,148)                 | Implementing Partner / Field Site   | Retail Point / Warehouse Location             |
| L6         | Village (*Umudugudu* — 14,837)           | Community / Target Beneficiary      | Individual Sales Representative / Asset Hub   |

### 3.6 Ragged trees

`org_tier.allow_skip = true` lets a tenant declare that a level is optional. Example: a rural Province with no urban Sectors may attach Villages directly to a District. The platform enforces that a node's `tier_level` is ≥ its parent's `tier_level + 1` and that any skipped levels are marked `allow_skip`.

---

## 4. Dynamic Asset Schema Engine

Tenants define their own asset shapes without touching code. The same `asset` table holds a tractor (MINAGRI), a network tower (MTN), and a brewing vat (Bralirwa).

### 4.1 Schema

```text
asset_template(
  id UUID PK,
  tenant_id UUID FK,
  code TEXT,                    -- 'LIVESTOCK', 'NETWORK_TOWER', 'BREWING_VAT'
  version INT,
  json_schema JSONB,            -- standard JSON Schema document
  published_at TIMESTAMPTZ,
  UNIQUE (tenant_id, code, version)
)

asset(
  id UUID PK,
  tenant_id UUID FK,
  org_node_id UUID FK,
  template_id UUID FK,          -- pins the (template, version) used at write time
  attributes JSONB,             -- validated against template.json_schema
  location GEOGRAPHY(Point,4326) NULL,
  ...lifecycle columns...
)
CREATE INDEX asset_attributes_gin ON asset USING GIN (attributes jsonb_path_ops);
```

The asset-core service validates `attributes` against the pinned template version on every write; expression indexes can be added per tenant for hot query paths (`((attributes->>'serial_number'))`).

This is consistent with [architecture-blueprint.md §6.2.3](blueprint.md), which already names `tenant_id` / `asset_class` as future partition keys.

### 4.2 Examples

- **MINAGRI livestock template** — `{ livestock_id, species, vaccination_status, last_vaccinated_at, holding_facility_id }`
- **MTN tower template** — `{ serial_number, network_tower_id, hardware_spec, maintenance_schedule }`
- **Bralirwa vat template** — `{ vat_number, capacity_litres, lining_material, last_cip_at }`

---

## 5. Cascading RBAC

Role assignments are tuples: `(user_id, role, scope_node_id)`. The effective permission is: *role X applies at scope_node_id and at every `ltree` descendant*.

- A user with `(auditor, AUDITOR, MINAGRI-National)` sees every asset under MINAGRI's entire 14,837-village subtree.
- A user with `(officer, CUSTODIAN, Sector-Nyamirambo)` sees only assets located at Nyamirambo and its Cells and Villages.
- A user with `(branch_mgr, CUSTODIAN, MTN-Branch-Kigali)` sees only that branch's inventory.

```mermaid
flowchart LR
  subgraph token["JWT claims (issued by auth-service)"]
    c1["sub: user-123"]
    c2["tid: MINAGRI"]
    c3["roles: [AUDITOR]"]
    c4["scopes: ['MINAGRI.Kigali.Gasabo']"]
  end
  token --> gw[gateway-service]
  gw --> core[asset-core-service]
  core --> chk{HierarchyAuthorizationManager}
  chk -- "asset.org_node.path <@ scope" --> allow[200 OK]
  chk -- "else" --> deny[403 Forbidden]
```

Two-stage enforcement:

1. **At token issuance** — `auth-service` resolves the user's scope roots from `organization-service`, embeds them as `scopes: [ltree, ...]` in the JWT.
2. **At the resource** — `asset-core-service` evaluates a `@PreAuthorize("@hierarchyAuth.canAccess(#assetId)")` via a `HierarchyAuthorizationManager` bean that joins the asset's `org_node.path` against the token's scope roots.

Rejected: per-resource Access Control Lists (ACLs) (does not scale to 14,837 villages × N assets).

---

## 6. Geospatial Support

Both `asset-core-db` and `organization-db` enable the **PostGIS** extension.

- `org_node.boundary GEOGRAPHY(MultiPolygon,4326)` — admin boundary polygon (loaded from national gazetteer or Keyhole Markup Language (KML) imports).
- `org_node.centroid GEOGRAPHY(Point,4326)` — quick label rendering.
- `asset.location GEOGRAPHY(Point,4326)` — physical position.
- Generalized Search Tree (GiST) indexes on all three.

Example queries:

```sql
-- assets within a sector polygon
SELECT a.* FROM asset a, org_node s
WHERE s.id = :sectorId
  AND ST_Intersects(a.location, s.boundary);

-- nearest 10 assets to a point
SELECT a.*, ST_Distance(a.location, :pt) AS d
FROM asset a
WHERE a.tenant_id = :tid
ORDER BY a.location <-> :pt
LIMIT 10;
```

```mermaid
flowchart LR
  ui[Angular UI / Mobile] -->|GET /assets/within?nodeId=...| gw[gateway]
  gw --> core[asset-core-service]
  core -->|ST_Intersects| pg[(asset-core-db<br/>PostGIS)]
  pg -->|rows| core
  core --> gw --> ui
```

---

## 7. Object Storage — MinIO

EquiTrack adopts **MinIO** as the platform-level S3-compatible object store. It serves five distinct workloads behind one operational surface:

| Workload | Bucket | Producer | Lifecycle |
|---|---|---|---|
| Asset photos & attachments | `equitrack-assets-<env>` | asset-core-service | versioned, 5 y |
| Audit Merkle-root anchors | `equitrack-audit-<env>` | asset-audit-service | versioned, Write Once Read Many (WORM), 10 y |
| Kafka tiered-storage segments | `equitrack-kafka-<env>` | Kafka brokers | per topic retention |
| OpenTelemetry (OTel) cold log/trace archive | `equitrack-otel-<env>` | OTel collector | 1 y |
| Tenant template attachments | `equitrack-templates-<env>` | organization-service | versioned, until tenant deletion |

**Topology.** 4-node distributed MinIO with Erasure Coding (EC:4 — two parity blocks); per-bucket versioning on for `equitrack-audit-*` and `equitrack-templates-*`; lifecycle rules tier objects older than 90 d to an external S3-compatible cold tier where the customer has one.

**Credentials.** Vault issues short-lived S3 access keys per workload via the AWS secrets engine pointed at MinIO's Security Token Service (STS) endpoint. No long-lived keys on disk. Workloads authenticate to Vault via AppRole credentials injected through compose secrets — same pattern as the database credentials in [architecture-blueprint.md §7.1](blueprint.md).

**Encryption.** Server-Side Encryption with S3-managed keys (SSE-S3) with keys rotated via Vault transit; Transport Layer Security (TLS) in transit; MinIO listens only on the internal compose network so only stack services can reach it.

**Pre-signed Uniform Resource Locator (URL) flow** (avoids proxying bytes through the Java Virtual Machine (JVM) tier — critical for low-bandwidth mobile clients):

```mermaid
sequenceDiagram
  participant UI as UI / Mobile
  participant CORE as asset-core-service
  participant V as Vault
  participant M as MinIO
  participant DB as asset-core-db

  UI->>CORE: POST /assets/{id}/attachments (filename, sha256, size)
  CORE->>V: get short-lived S3 creds (cached)
  V-->>CORE: ak/sk (15 min TTL)
  CORE->>M: create pre-signed PUT URL (10 min, content-sha256 bound)
  M-->>CORE: signed URL
  CORE->>DB: INSERT attachment(pending, key, sha256, tenant_id)
  CORE-->>UI: { uploadUrl, key }
  UI->>M: PUT bytes (direct)
  M-->>UI: 200 OK
  UI->>CORE: POST /assets/{id}/attachments/{key}/commit
  CORE->>M: HEAD object, verify sha256 + size
  CORE->>DB: UPDATE attachment SET status='committed'
  CORE-->>UI: 200 OK
```

---

## 8. Offline-First Sync API

The mobile client is **future work**, but the server contract is specified now so any future client (React Native, Flutter, or another team's app) plugs in without server changes.

### 8.1 Identity & ordering

- Each device gets a `client_id` (UUID) on first registration, bound to a user and tenant.
- Each mutation produced offline carries a per-device monotonic `op_id` (Lamport-style — strictly increasing within `client_id`, no global ordering required).
- Mutations are batched and submitted with an `Idempotency-Key` per operation so retries are safe (reusing the existing pattern from [architecture-blueprint.md §6.3](blueprint.md)).

### 8.2 Endpoints

`POST /sync/push`

```json
{
  "client_id": "…",
  "operations": [
    { "op_id": 142, "type": "ASSET_UPDATE", "asset_id": "…", "attributes": {...}, "client_ts": "…", "idempotency_key": "…" }
  ]
}
```

`GET /sync/pull?since=<server_seq>&scope=<node_path>` — returns server state changes the device has not yet seen, filtered by RBAC scope.

### 8.3 Conflict resolution

**Last-Writer-Wins (LWW) by server timestamp** at field granularity for scalar fields. Every overwrite emits a full `AssetUpdated` event to `asset-audit-service` so the overwritten value is recoverable from the immutable audit log — the audit ledger is the safety net, not the merge engine. Rejected: full Conflict-free Replicated Data Types (CRDTs) (complexity not justified at expected mutation rates of < 100 ops/device/day for the field-officer use case).

### 8.4 Attachments

Photos/scans captured offline are queued locally and uploaded via the §7 pre-signed URL flow once connectivity returns; the metadata row is created via `/sync/push` with a `pending` attachment reference that is reconciled on upload commit.

---

## 9. Cross-References & Closed Open Questions

This document closes the following items in `architecture-blueprint.md §9`:

- **#4 Multi-region** — orthogonal to this work; remains open.
- **#5 Multi-tenancy** — **closed**: row-level isolation in v2 with tenant_id propagation as specified in §2; namespace/cluster-per-tenant deferred to v3.

It also flips the following §3 non-goals:

- *"Multi-tenancy in v1"* → **new Goal G9** in §2: "Multi-tenant hierarchical isolation with per-tenant configurable structure."
- *"Native mobile clients (Angular web only)"* → softened: "Mobile clients consume the sync API specified in `hierarchy-and-multitenancy.md` §8; native mobile delivery is out of scope for v2 but the contract is fixed."
