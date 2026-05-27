# Architectural Decision Record (ADR)-006 — Transactional outbox + Debezium Change Data Capture (CDC) for Kafka publication

**Status:** Accepted

## Context
Dual-writing to Postgres and Kafka inside a single business transaction has no atomic primitive — a process crash between the commit and the Kafka ack drops the event. EquiTrack's audit ledger (and downstream depreciation triggers) cannot tolerate lost events.

## Decision
Services write the domain row and an `outbox` row in the same Database (DB) transaction. Debezium reads the Postgres Write-Ahead Log (WAL) and republishes outbox rows to Kafka topics. A direct Kafka producer is acceptable in Sprints 1–3 to keep velocity; outbox + Debezium is mandatory before any production cutover (replaces direct producer in Sprint 9+).

## Alternatives
- Direct Kafka producer with idempotency — rejected for prod: still loses events on crash between DB commit and Kafka send.
- Two-phase commit — rejected: operationally fragile, Kafka does not support eXtended Architecture (XA).

## Consequences
- (+) At-least-once delivery with no event loss.
- (+) WAL is the single source of truth — fixes ordering and replay.
- (−) Adds Debezium operational footprint.
- (−) Consumers must be idempotent (already required for [[ADR-016]] offline sync).
