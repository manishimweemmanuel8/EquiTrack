# ADR-014 — Cascading RBAC Scoped by Org Subtree

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [ADR-012](ADR-012-ltree-hierarchy.md), [hierarchy-and-multitenancy.md §5](../hierarchy-and-multitenancy.md) |

## Context

A Ministry auditor must see every asset under MINAGRI's 14,837-village subtree; a Sector officer must see only the Sector and its Cells and Villages; an MTN Branch Manager must see only their Branch. Authority cascades down the hierarchy and stops at the assigned node's subtree boundary.

## Decision

- Role assignments are tuples `(user_id, role, scope_node_id)`. A user may have many tuples.
- Effective permission = *role applies at `scope_node_id` and at every `ltree` descendant of that node*.
- **Two-stage enforcement.**
  1. At token issuance, `auth-service` resolves the user's scope-root paths from `organization-service` and embeds them as `scopes: [ltree, ...]` in the JWT.
  2. At each resource, the owning service evaluates `@PreAuthorize("@hierarchyAuth.canAccess(#id)")` via a `HierarchyAuthorizationManager` that joins the target row's `org_node.path` against the token's scope roots using `<@`.

## Alternatives Considered

- **Flat per-resource ACLs** — explodes at 14k+ villages × N assets per village; admin UX is untenable.
- **Single-role-per-user** — cannot express "auditor at one Ministry + custodian at one Sector" simultaneously.
- **OPA policy engine** — viable but adds a sidecar and policy-rollout pipeline; the subtree check is simple enough to keep inline.

## Consequences

- **Positive.** Admin model matches the org chart 1:1 — a real-world hierarchy *is* the permission surface.
- **Negative.** Tokens grow with the number of scope roots; mitigated by collapsing redundant scopes (a parent absorbs its descendants) at issuance.
- **Performance.** The `<@` check rides the existing GiST index on `org_node.path` (ADR-012) — no extra storage.
