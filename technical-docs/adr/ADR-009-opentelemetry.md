# Architectural Decision Record (ADR)-009 — OpenTelemetry as the single instrumentation standard

**Status:** Accepted

## Context
Distributed traces are essential for debugging the asset → audit → depreciation pipeline. Mixing vendor Software Development Kits (SDKs) would fragment trace context and lock us to a single backend.

## Decision
OpenTelemetry (OTel) is the only instrumentation Application Programming Interface (API) used by EquiTrack services. Java Virtual Machine (JVM) services use the OTel Java agent; the Angular User Interface (UI) uses the OTel browser SDK. The OTel Collector ships traces to whichever backend each environment runs (Tempo in dev/staging; Jaeger or vendor in prod). Metrics continue via Micrometer + Prometheus for now.

## Alternatives
- Vendor-native SDK (Datadog/NewRelic) — rejected: lock-in.
- Zipkin SDK — rejected: smaller ecosystem.

## Consequences
- (+) Backend-agnostic; swap vendors via Collector config.
- (+) Trace context propagated across Kafka via the OTel Kafka instrumentation.
- (−) OTel semconv churn historically — pin versions.
