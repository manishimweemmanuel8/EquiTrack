# Architectural Decision Record (ADR)-002 — Apache Kafka as integration backbone

**Status:** Accepted

## Context
EquiTrack needs asynchronous, durable, replayable inter-service communication: asset lifecycle → audit ledger, depreciation triggers, organization changes that fan out to consumers. Synchronous Hypertext Transfer Protocol (HTTP) fan-out would couple availability and lose replay.

## Decision
Apache Kafka (Kafka Raft — KRaft mode, 3-broker prod cluster, 1-broker dev) is the canonical async transport. Topics follow `<domain>.<aggregate>.events` naming. Producers serialize to JavaScript Object Notation (JSON) in v1; Schema Registry + Avro adopted in [[ADR-010]].

## Alternatives
- RabbitMQ — rejected: weaker replay and stream-processing story.
- HTTP webhooks — rejected: at-most-once, no fan-out, brittle.

## Consequences
- (+) Replayable audit pipeline (foundation for [[ADR-016]] offline-sync recovery).
- (+) Decouples producer and consumer deploy cadence.
- (−) Operational complexity (KRaft tuning, retention policy).
- (−) Eventual consistency must be designed for at the User Interface (UI).
