# Architectural Decision Record (ADR)-019 — Per-Tenant Variable-Depth Hierarchy via `org_tier`

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [ADR-012](ADR-012-ltree-hierarchy.md), [hierarchy-and-multitenancy.md §3](../architecture/multitenancy.md) |

## Context

The platform's market spans organisations whose hierarchies differ not just in tier *names* but in tier *count*:

- MINAGRI (Rwandan public sector) needs **6** tiers — National / Province / District / Sector / Cell / Village.
- MTN Rwanda (private) needs **3** — Corporate / Branch / Retail Point.
- Airtel Africa (private, multi-country) needs **10** — Group / Country / Region / Zone / Circle / Cluster / Town / Site / Tower / SIM-agent.
- A Non-Governmental Organization (NGO) might want 4 — Global Headquarters (HQ) / Country Office / Program / Implementing Partner.

Treating depth as a platform constant (even if the constant is "six, like Rwanda") forces every tenant into a foreign shape and is a market-blocking choice.

## Decision

Hierarchy depth and tier semantics are **per-tenant configuration**, never platform code.

- Each tenant has an ordered list of rows in `org_tier(tenant_id, level, code, display_name, allow_skip)`.
- Each `org_node` carries a `tier_level` referencing one of its tenant's `org_tier` rows.
- Platform code references tiers exclusively via the tenant's `org_tier` table — never by literal name or fixed level number.
- `org_tier.allow_skip = true` lets a tenant declare a level optional, so trees can be ragged (e.g., a Village attached directly to a District where no Sector exists).
- An invariant enforced at write time: a node's `tier_level` must be greater than its parent's `tier_level`, and any skipped intervening levels must be marked `allow_skip = true`.

## Alternatives Considered

- **Fixed six-tier schema (Rwanda-shaped).** Simple but ships a Rwandan-government product, not a platform — rejected on market grounds.
- **Fixed deep schema (e.g., always ten levels).** Pads every public-sector or NGO tenant with empty columns; encourages misuse; cosmetic only.
- **Free-form depth with no `org_tier` registry.** Permits depth variation but leaves UIs without a label vocabulary and prevents tenant-level validation ("a Cell may not parent a Province").

## Consequences

- **Positive.** The same schema serves all three sectors (public / NGO / private) and arbitrary tier counts. New tenant verticals onboard via configuration, not migration.
- **Negative.** Validation logic must consult `org_tier` on every node insert/move — cached aggressively in `organization-service` since the table is small and almost never changes after initial setup.
- **Reporting.** Cross-tenant analytics cannot assume a common "Level 3" semantic. Aggregations group by tenant or by tier `code`, never by raw level number.
