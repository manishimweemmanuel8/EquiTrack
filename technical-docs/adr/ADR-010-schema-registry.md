# Architectural Decision Record (ADR)-010 — Schema Registry as the source of truth for Kafka contracts

**Status:** Accepted

## Context
Kafka payloads must evolve without breaking consumers. Plain JavaScript Object Notation (JSON) with no central registry lets producers ship breaking changes silently.

## Decision
A Confluent-compatible Schema Registry holds the canonical schema for every Kafka topic. v1 payloads remain JSON-with-JSON-Schema (`technical-docs/contracts/events/*.v1.json`); we migrate to Avro + Schema Registry in Sprint 9+ once volume justifies the operational cost. Backward compatibility is the registry's compatibility mode.

## Alternatives
- File-only schemas (status quo of contracts dir) — sufficient for early sprints; lacks runtime enforcement.
- Protobuf — viable; JSON + Avro chosen for tooling familiarity.

## Consequences
- (+) Breaking schema changes are blocked at the registry, not at the consumer.
- (+) Auto-generated client types from the registry.
- (−) Yet another stateful service to operate.
