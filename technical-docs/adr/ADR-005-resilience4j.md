# Architectural Decision Record (ADR)-005 — Resilience4j for synchronous resilience

**Status:** Accepted

## Context
Synchronous service-to-service calls (e.g., `asset-core-service` → `organization-service` for scope validation) need circuit breakers, retries, and bulkheads to prevent cascading failure when a dependency degrades.

## Decision
Resilience4j (Spring Boot 3 integration) provides circuit breakers, retry with exponential backoff, bulkheads, and rate limiters. Configurations live in each service's `application.yml` and may be overridden per-environment via Consul Key/Value (KV).

## Alternatives
- Hystrix — rejected: archived.
- Reverse-proxy / mesh-level retries only — rejected: infrastructure-level retries lack application-aware fallback logic.

## Consequences
- (+) Application has fine-grained fallback control.
- (+) Integrates with Micrometer for observability.
- (−) One more annotation set to maintain on hot paths.
