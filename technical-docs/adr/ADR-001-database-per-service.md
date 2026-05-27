# Architectural Decision Record (ADR)-001 — Database-per-service

**Status:** Accepted

## Context
Microservices that share a database become coupled through schema, blocking independent deploys and creating cross-team contention on migrations. EquiTrack has 5+ services with distinct domains (identity, asset core, hierarchy, audit, depreciation).

## Decision
Each backend service owns its own Postgres schema (or, for `asset-audit-service`, its own MongoDB database). No service reads another service's tables directly; inter-service data flows over Kafka events or Hypertext Transfer Protocol (HTTP) Application Programming Interfaces (APIs). Logical isolation today (separate schemas, one Postgres cluster); physical isolation (separate clusters) reserved for scale or compliance.

## Alternatives
- Shared schema with table prefixes — rejected: re-introduces deploy coupling.
- Database-per-service from day one with separate clusters — deferred: not justified for current scale.

## Consequences
- (+) Independent migrations; no cross-team migration coordination.
- (+) Each service can pick its data store (Postgres for transactional, Mongo for audit ledger).
- (−) Joins across domains require API calls or denormalized projections.
- (−) Cross-service referential integrity is application-enforced.
