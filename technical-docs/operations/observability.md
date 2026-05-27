# Observability

EquiTrack's observability follows the **three pillars** model — metrics, logs, traces — correlated by World Wide Web Consortium (W3C) `traceparent` so an alert in Grafana drills down into the matching log lines and the matching trace span without context switching.

The single instrumentation standard is **OpenTelemetry** ([Architectural Decision Record (ADR)-009](../adr/ADR-009-opentelemetry.md)).

## Stack

```mermaid
flowchart LR
  apps[Application services<br/>OTel SDK]
  collector{{OpenTelemetry Collector}}
  prom[(Prometheus)]
  loki[(Loki)]
  tempo[(Tempo)]
  grafana[[Grafana]]

  apps -- OTLP/gRPC --> collector
  collector --> prom
  collector --> loki
  collector --> tempo
  prom & loki & tempo --> grafana
```

| Concern | Source                                                  | Sink       | Surfaced in |
| ------- | ------------------------------------------------------- | ---------- | ----------- |
| Metrics | Micrometer → `/actuator/prometheus`                     | Prometheus | Grafana     |
| Traces  | OpenTelemetry (OTel) Software Development Kit (SDK) (W3C `traceparent` propagated through gateway) | Tempo      | Grafana     |
| Logs    | JavaScript Object Notation (JSON)-structured to stdout, scraped from container logs  | Loki       | Grafana     |

## What every service exposes

Every backend service includes `spring-boot-starter-actuator` and exposes:

| Endpoint                          | Purpose                                  |
| --------------------------------- | ---------------------------------------- |
| `/actuator/health`                | Liveness + readiness (used by compose)   |
| `/actuator/info`                  | Build + git metadata                     |
| `/actuator/prometheus`            | Micrometer metrics in Prometheus format  |
| `/actuator/gateway` (gateway only)| Active route table                       |
| `/actuator/circuitbreakers`       | Resilience4j state per circuit           |

## OpenTelemetry collector

Configured in [`deploy/docker/otel-collector.yaml`](../../deploy/docker/otel-collector.yaml). Receives OpenTelemetry Protocol (OTLP) from every service, fans metrics out to Prometheus exposition and traces to Tempo (or a downstream OTLP exporter such as Honeycomb / Grafana Cloud in production).

## Grafana

A first dashboard, `EquiTrack — Service Overview`, is committed under `deploy/observability/grafana/dashboards/`. It includes:

- Java Virtual Machine (JVM) heap, Garbage Collection (GC) pause, thread count (per service)
- Hypertext Transfer Protocol (HTTP) server request rate, latency 50th/95th/99th percentile (p50/p95/p99) (per service, per route)
- Kafka consumer lag (per consumer group)
- Postgres connection-pool utilization (HikariCP)
- Resilience4j circuit-breaker state transitions

Open Grafana once the stack is up:

```bash
docker compose up -d grafana
# http://localhost:3000  (admin/admin on first login)
```

Datasources are provisioned from `deploy/observability/grafana/provisioning/`.

## Tracing a request end-to-end

Every request entering the gateway gets a W3C `traceparent` header. The header propagates through Feign calls and is set on Kafka headers for async hops ([ADR-009](../adr/ADR-009-opentelemetry.md)). In Tempo:

1. Search for the user's request by `http.target` or `tenant.id`.
2. Drill into the span tree — gateway → auth → asset-core → kafka publish.
3. Jump from a span to the matching log lines in Loki by `trace_id`.

## Service Level Indicator / Service Level Objective (SLI/SLO) targets

| Indicator              | SLI                                          | SLO target            |
| ---------------------- | -------------------------------------------- | --------------------- |
| Read availability      | success / total of edge read endpoints       | 99.9 % monthly        |
| Edge read latency      | p95 / p99 of read endpoints at the gateway   | p95 ≤ 300 ms, p99 ≤ 800 ms |
| Write availability     | success / total of edge write endpoints      | 99.5 % monthly        |
| Audit completeness     | events captured / lifecycle mutations        | 100 %                 |
| Depreciation reproducibility | golden-file test parity per release    | 100 %                 |

Error budgets are tracked from the same Prometheus series. Burn-rate alerts route to the on-call channel.

## Adding a metric

1. In service code, inject `MeterRegistry` and create the meter:
   ```java
   var counter = Counter.builder("custody.transfer.completed")
       .description("Custody transfers that reached ACCEPTED state")
       .tag("tenant", tenant)
       .register(meterRegistry);
   counter.increment();
   ```
2. Verify locally at `/actuator/prometheus`.
3. Add a Grafana panel in the dashboard JSON and commit it.

## Logs convention

Logs are JSON to stdout, captured by the container runtime. Required fields: `timestamp`, `level`, `logger`, `message`, `trace_id`, `span_id`, `tenant_id` (when in tenant context), `actor_id` (when authenticated).

Do not log secrets, raw JSON Web Tokens (JWTs), or Personally Identifiable Information (PII) outside the audit trail.
