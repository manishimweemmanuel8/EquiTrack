# ADR-023: Loki for centralized logs

- **Status:** Accepted
- **Date:** 2026-05-27
- **Companion of:** ADR-009 (OpenTelemetry collector for metrics & traces)

## Context

Each service ran with Spring Boot's default text logback layout to stdout; logs were only useful per-pod via `kubectl logs`. Cross-service incident triage required jumping between pods, and trace-id correlation across services was impossible.

## Decision

- **Logback JSON encoding** via `net.logstash.logback:logstash-logback-encoder`, included in `shared-domain` so every service inherits it. MDC keys carried in every line: `tenant_id`, `trace_id`, `span_id`, `user_id`, `service`.
- **Promtail DaemonSet** ships container stdout to **Loki**, which lives next to Prometheus/Tempo in the existing observability stack.
- **Grafana** is the unified UI: a single trace-id query in `Explore` returns logs (Loki) + traces (Tempo) + metric panels (Prometheus) for the same incident.

## Consequences

- ✅ "Find every log line that participated in trace X" is one query: `{service=~".+"} | json | trace_id="…"`.
- ✅ `tenant_id` MDC makes per-tenant audit retrieval trivial — important for legal/compliance asks (GDPR Article 15 access requests).
- ✅ JSON encoding is gated by `springProfile name="!local & !test"`; local dev keeps the pretty pattern layout, so `mvn spring-boot:run` doesn't dump JSON to the terminal.
- ⚠️ Promtail + Loki not yet in compose or Helm. The encoder ships logs that nothing yet consumes off the pod's stdout. Follow-up: a `loki-stack` subchart or sidecar.
- ⚠️ Log volume estimate: ~50 GB/day at 100 RPS sustained per service. Loki retention defaults to 7 d for unindexed lines; needs ops decision on cost vs retention.

## Alternatives considered

- **ELK stack (Elasticsearch + Logstash + Kibana):** rejected. Higher operational cost; we don't need full-text inverted indexing for the volumes EquiTrack will have.
- **AWS CloudWatch Logs Insights:** valid for AWS-only deploys; doesn't fit on-prem deployments which several Rukoni-lab partners will run.
- **Stream logs into Kafka and consume from a separate pipeline:** considered. Defers a real solution and adds a topic to maintain.
