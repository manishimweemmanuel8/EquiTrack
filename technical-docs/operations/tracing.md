# Distributed tracing

EquiTrack uses the **OpenTelemetry Java auto-instrumentation agent** in every JVM
service. The agent is attached via `JAVA_TOOL_OPTIONS` in the Helm deployment
template (and in `docker-compose.prod.yml` for local prod-mode).

## What's auto-instrumented

The agent already covers — no code needed:

- Spring WebMVC / WebFlux server spans (`http.server.*`)
- RestClient / RestTemplate / WebClient client spans (`http.client.*`)
- Spring Kafka producer/consumer (`messaging.kafka.*`, `messaging.destination.name`, `messaging.system="kafka"`)
- JDBC (Hibernate) statements
- MongoDB driver operations

Context propagates via standard W3C `traceparent` + `tracestate` headers for HTTP, and via Kafka record headers (`traceparent`) for messaging spans. The Kafka instrumentation links the consumer span to the producer span automatically, so a single trace shows `gateway → asset-core → outbox emit → audit consumer`.

## What we add on top

### MDC enrichment (already wired)

The OTel logging instrumentation puts `trace_id` and `span_id` into Logback MDC.
[`shared-domain/src/main/resources/logback-equitrack.xml`](../../shared-domain/src/main/resources/logback-equitrack.xml) includes both keys in the JSON log line, alongside `tenant_id` (set by `TenantFilter`) and `user_id` (set by the JWT validation filter).

This means `Grafana > Explore > Loki` with a query like `{service="asset-core-service"} | json | trace_id="abc123…"` returns every log line from every service participating in a given trace.

### Required environment

```
JAVA_TOOL_OPTIONS=-javaagent:/otel/opentelemetry-javaagent.jar
OTEL_EXPORTER_OTLP_ENDPOINT=http://otel-collector:4317
OTEL_RESOURCE_ATTRIBUTES=service.name=${SPRING_APPLICATION_NAME},service.version=${IMAGE_TAG},deployment.environment=${ENV}
OTEL_TRACES_SAMPLER=parentbased_traceidratio
OTEL_TRACES_SAMPLER_ARG=0.1
```

Sampling at 10% is the prod default; bumps to 100% temporarily for incident triage are safe under current throughput.

## Verification

Acceptance from the prod-readiness plan, D1:

> Single trace shows authn → gateway → asset-core → outbox → audit consumer span.

After deploy, drive one full request and check the trace in Tempo:

```bash
TOKEN=$(scripts/get-test-token.sh)
curl -H "Authorization: Bearer $TOKEN" \
     -H "X-Trace-Capture: 1" \
     -X POST https://gateway.equitrack.io/api/asset-core/assets \
     -d @fixtures/asset-register.json

# Pull the W3C traceparent from response headers, then:
open "https://grafana.equitrack.io/explore?orgId=1&queries=[{\"datasource\":\"Tempo\",\"query\":\"$TRACE_ID\"}]"
```

A correctly wired trace will include spans tagged with `messaging.system="kafka"` for the `asset.lifecycle.events.v1` produce + the audit consumer's `process` span linked by `links: [{traceId: ..., spanId: ...}]`.

## Known limitations

- **WebFlux + Reactor context propagation** in the gateway can drop context across operator boundaries if downstream calls are made off the main reactive chain. The agent compensates via `reactor.netty` instrumentation but custom `Schedulers.parallel()` jumps may need explicit `Context.taskWrapping`.
- **Custom `@Async` methods** — annotate the task executor with `@WithSpan` (or wrap in `Span.current().makeCurrent()`) if spans should appear under the parent.
- **Sampling decisions are sticky per trace** — a sampled trace will collect all spans; an unsampled trace collects none. For SLO debugging keep the sampler ratio ≥ 0.1.
