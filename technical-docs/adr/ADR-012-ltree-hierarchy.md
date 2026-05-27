# Architectural Decision Record (ADR)-012 — Adjacency List + label tree (ltree) Materialized Path for Org Hierarchy

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [ADR-019](ADR-019-variable-depth-hierarchy.md), [hierarchy-and-multitenancy.md §3](../architecture/multitenancy.md) |

## Context

EquiTrack v2 must store organisational trees of arbitrary depth — six tiers for the Rwandan public sector, three for MTN, ten for Airtel — with potentially 15,000+ leaf nodes per tenant (Rwanda alone has 14,837 villages). The most common queries are subtree reads ("all assets under this Sector") triggered on every authorised request, so descendant queries must be O(log n) or better.

## Decision

Store `org_node` with both:

- a classical **adjacency list** (`parent_id` self-Foreign Key — FK) — natural for inserts, moves, and direct-parent traversal,
- a **materialized path** in a Postgres `LTREE` column with a Generalized Search Tree (GiST) index — gives O(log n) ancestor (`<@`) and descendant (`@>`) queries, lexical ordering, and label-array operators usable for Role-Based Access Control (RBAC) scope checks.

Path values are dense integer labels (`1.4.27.408.2105.14820`) maintained by application code on insert/move; rebuilds are rare and run online.

## Alternatives Considered

- **Closure table** — explicit `(ancestor_id, descendant_id, depth)` row per pair. Excellent read performance but write amplification on subtree moves is O(subtree²); painful at 14k-node trees.
- **Nested sets** (Modified Preorder Tree Traversal) — fast reads but every insert/move requires renumbering large swaths of the table; not viable under concurrent admin writes.
- **Recursive Common Table Expression (CTE) on adjacency list alone** — works but every descendant query is O(n); not acceptable on the hot path.
- **Graph database (Neo4j)** — full power but adds a second datastore + operator burden purely for one bounded context.

## Consequences

- **Positive.** Single Postgres engine, no new operator; subtree reads sub-millisecond; works seamlessly with PostGIS (ADR-015) on the same table.
- **Negative.** Move operations must atomically update paths of all descendants — handled in a single Structured Query Language (SQL) `UPDATE … WHERE path <@ old_path` and emits one `OrgNodeMoved` event regardless of subtree size.
- **Migration cost.** None — `organization-db` is greenfield.
