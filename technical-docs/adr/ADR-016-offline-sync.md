# Architectural Decision Record (ADR)-016 — Offline Sync via Per-Device Lamport `op_id` + Last-Writer-Wins (LWW) + Audit Recovery

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [hierarchy-and-multitenancy.md §8](../architecture/multitenancy.md) |

## Context

Many target sites — Rwandan *Umudugudu* visits, NGO field stations — have intermittent connectivity. Field officers must record asset events on-device and reconcile when the network returns. The mobile client is future work, but the **server contract** must be fixed now so any future client (React Native, Flutter, another team's app) integrates without server changes.

## Decision

- Each device is registered to a `(client_id Universally Unique Identifier — UUID, user_id, tenant_id)` tuple.
- Each mutation produced offline carries a per-device monotonic `op_id` (Lamport-style: strictly increasing within `client_id`, no global ordering required).
- Mutations are submitted in batches to `POST /sync/push` with an `Idempotency-Key` per operation (reuses the §6.3 convention from the blueprint).
- Server state deltas are pulled with `GET /sync/pull?since=<server_seq>&scope=<node_path>`, Role-Based Access Control (RBAC)-filtered by the user's scope.
- **Conflict policy: Last-Writer-Wins by server timestamp** at field granularity for scalar fields. Every overwrite emits a full `AssetUpdated` event to the audit ledger so overwritten values are recoverable — the audit log is the safety net, not the merge engine.
- Attachments (photos, scans) queue locally and upload via the MinIO pre-signed-Uniform Resource Locator (URL) flow (ADR-018) when connectivity returns.

## Alternatives Considered

- **Full Conflict-free Replicated Data Types (CRDTs)** (Yjs / Automerge) — strong eventual consistency without an authoritative merger, but the complexity, payload growth, and tooling burden are unjustified at the expected rate of < 100 ops/device/day.
- **Operational Transformation** — historically a Google-Docs-class concurrency model; far more than the field-officer use case needs.
- **Server-authoritative only (no offline writes)** — incompatible with the village-level field reality.

## Consequences

- **Positive.** Simple semantics; bounded server state; mobile teams can ship on day one against a fixed contract.
- **Negative.** LWW can silently overwrite — mitigated by the audit-ledger recovery path and by surfacing conflicts in the UI when `client_ts` and `server_ts` diverge by more than a threshold.
- **Future-proof.** If a tenant later needs CRDT semantics for a specific field, the field can be marked `merge_strategy = crdt` in the asset template without changing the sync transport.
