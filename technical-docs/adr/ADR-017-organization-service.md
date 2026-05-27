# Architectural Decision Record (ADR)-017 — Dedicated `organization-service` for Tenancy + Hierarchy

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [architecture-blueprint.md §6.2.7](../architecture/blueprint.md), [hierarchy-and-multitenancy.md](../architecture/multitenancy.md) |

## Context

EquiTrack v2 introduces tenants, a configurable org tier model, the org node tree, and a per-tenant asset template registry. These concerns need a home. Three candidates were considered: extend `auth-service`, extend `asset-core-service`, or create a new microservice.

## Decision

Create a new `organization-service` with its own `organization-db` (PostgreSQL 17 + label tree (ltree) + PostgreSQL Geographic Information System extension (PostGIS)). It owns: `tenant`, `org_tier`, `org_node`, `asset_template`, and role-scope assignments. It is called synchronously by `auth-service` (at token issuance for scope resolution) and by `asset-core-service` (for template lookup and scope validation), and produces the `organization.events` Kafka topic.

## Alternatives Considered

- **Extend `auth-service`.** Tenants and roles are identity concerns, so this is tempting. But `auth-service` is on the hot read path for every request — coupling its release cadence to admin-heavy hierarchy Create/Read/Update/Delete (CRUD) inflates its blast radius. It would also force `auth-db` to host ltree/PostGIS extensions it otherwise does not need.
- **Extend `asset-core-service`.** Keeps hierarchy close to the assets that reference it, but violates the database-per-service principle (G2) — `asset-core-db` would hold tenancy state used by *every* other service, becoming a de-facto shared schema.

## Consequences

- **Positive.** True bounded context; independent release cadence; `auth-service` stays a thin identity surface; the hierarchy/template engine can evolve (e.g., add federation, CRDT-ish merge for cross-tenant federations) without entangling asset lifecycle.
- **Negative.** One more service to operate and deploy; one more Postgres container. Justified by the size of the bounded context (four root aggregates) and by its central role in v2's multi-tenant story.
- **Cross-service contracts.** `auth-service` ↔ `organization-service` and `asset-core-service` ↔ `organization-service` calls are Feign + Resilience4j over the internal compose network, same pattern as elsewhere in the platform.
