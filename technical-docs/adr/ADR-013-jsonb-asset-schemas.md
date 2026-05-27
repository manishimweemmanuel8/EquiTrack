# Architectural Decision Record (ADR)-013 — JSON Binary (JSONB) + Per-Tenant JavaScript Object Notation (JSON) Schema for Dynamic Asset Attributes

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [hierarchy-and-multitenancy.md §4](../architecture/multitenancy.md) |

## Context

The same EquiTrack deployment must represent assets as heterogeneous as livestock (MINAGRI), network towers (MTN), and brewing vats (Bralirwa). Hard-coding a fixed column set on the `asset` table forces every tenant into the same shape and blocks the platform's multi-sector market thesis. Tenants must be able to publish new asset templates **without a code release**.

## Decision

- Store flexible attributes in a single `asset.attributes JSONB` column.
- Each tenant publishes versioned JSON Schemas in `asset_template(tenant_id, code, version, json_schema)`.
- Every `asset` row pins the `(template_id, template_version)` it was written under; the asset-core service validates `attributes` against that exact version on every write.
- Index hot attributes via Postgres Generalized Inverted Index (GIN) (`jsonb_path_ops`) globally, plus per-tenant expression indexes for known query keys.

## Alternatives Considered

- **MongoDB-per-tenant for assets** — natural fit for dynamic shapes but breaks the database-per-service principle (G2) and doubles operational surface (two engines for one bounded context).
- **Column-per-attribute via DDL** — fast queries but unbounded schema sprawl (thousands of columns), DDL-on-write contention, and tenant-cross-pollination risk.
- **Entity-Attribute-Value (EAV)** — schema-free but query-hostile and well-known to perform poorly at this scale.

## Consequences

- **Positive.** Tenants self-serve; one storage engine; standard JSON Schema tooling for validation and form generation in the UI.
- **Negative.** Type safety lives in JSON Schema, not the Database (DB) — mitigated by validating on every write and by emitting `AssetTemplatePublished` to the audit ledger so historic shapes are recoverable.
- **Indexing discipline.** Per-tenant expression indexes require admin tooling; without it, large tenants pay GIN-only scan costs.
