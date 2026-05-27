# Runbooks

Quick-action playbooks for the most common production and dev incidents. Each runbook has the same shape: **Symptom → First check → Likely cause → Action → Verification → Postmortem hooks**.

## Service is unhealthy

**Symptom:** `docker compose ps` shows a service stuck in `unhealthy`; gateway returns 503 for its routes.

1. **First check:** `docker compose logs --tail 200 <service>`
2. **Likely causes:**
   - Database container not yet healthy (check `depends_on` order).
   - Vault unsealed but AppRole not configured.
   - Flyway migration failed on startup.
3. **Action:**
   ```bash
   docker compose restart <service>
   docker compose logs -f <service>
   ```
4. **Verification:** `curl http://localhost:<port>/actuator/health` returns `{"status":"UP"}`.
5. **If recurring:** open an issue with logs; consider promoting to an Architectural Decision Record (ADR) if the failure exposes a topology gap.

## Database migration failed

**Symptom:** Service exits at startup with `FlywayException`.

1. **First check:** inspect the failing migration filename in the log.
2. **Action:**
   - **Do not** edit the failed `V<N>__*.sql` if it has already been applied elsewhere.
   - Add `V<N+1>__fix_<name>.sql` that rolls forward.
   - For a local-only Database (DB), you can `docker compose down -v` and start over.
3. **Verification:** `docker compose up -d <service>` succeeds; check `flyway_schema_history` table.

## Kafka consumer lag is climbing

**Symptom:** Grafana panel `Kafka Consumer Lag` exceeds threshold for a consumer group.

1. **First check:** which topic? Which consumer? Open Kafka User Interface (UI) at `http://localhost:8090`.
2. **Likely causes:**
   - Consumer pod down or restarting in a crash loop.
   - Dead Letter Queue (DLQ) filling (poison message).
   - Burst producer load.
3. **Action:**
   - If crash loop: see "Service is unhealthy".
   - If poison message: inspect DLQ, decide to replay or drop per [contracts/README.md](../contracts/README.md) governance.
   - If burst: `docker compose up -d --scale <consumer-service>=N`.
4. **Verification:** lag returns to baseline within 10 minutes.

## Cross-tenant data leaking suspected

**Symptom:** an audit query returns rows whose `tenant_id` differs from the authenticated user's tenant.

> **Severity: CRITICAL.** This is a Class-A bug per [P7 in product/specification.md](../product/specification.md). Treat as a security incident.

1. **First action:** rotate JSON Web Tokens (JWTs) (force re-issue) on the affected service; consider a maintenance banner.
2. **Investigate:**
   - Was the `tenantFilter` enabled on the session? (`HibernateTenantFilterAspect` log)
   - Was the controller method `@Transactional` so the filter binds to the same session?
   - Was the request a raw Structured Query Language (SQL) bypass?
3. **Action:** add a failing integration test reproducing the leak; ship the fix; backfill an audit query to enumerate leaked rows.
4. **Postmortem:** required. Blameless.

## Depreciation run produced different numbers

**Symptom:** golden-file test fails; auditors report `DepreciationRun` re-execution diverges from historic outputs.

> **Severity: HIGH.** Violates [P4 in product/specification.md](../product/specification.md).

1. **First check:** `ChecksumService` output for the run.
2. **Likely causes:**
   - Calculator code changed without bumping `methodVersion`.
   - Asset inputs mutated (cost, salvage, useful life) after the run.
   - Timezone or rounding-mode drift in Java Virtual Machine (JVM).
3. **Action:** freeze code; reproduce locally; identify the divergent line; backfill a corrected run with a new `runId` and `supersedes` link to the original.

## Token validation failing on every service

**Symptom:** every service returns 401 simultaneously.

1. **First check:** is Keycloak healthy? `docker compose logs keycloak`.
2. **Likely causes:**
   - JWT signing key rotated; services still cache the old JSON Web Key Set (JWKS).
   - Clock skew between services and Keycloak.
3. **Action:**
   - Restart services to refresh JWKS cache.
   - Verify host time sync (Network Time Protocol — NTP).

## Vault sealed

**Symptom:** services fail to start; logs say `vault is sealed`.

1. **Action:** in dev, `docker compose restart vault` re-runs the auto-unseal init script. In prod, follow your unsealing runbook with the unseal keys.
2. **Verification:** `vault status` shows `Sealed: false`.

## MinIO bucket missing

**Symptom:** asset picture upload returns 500; logs reference `NoSuchBucketException`.

1. **First check:** Was the bucket created? `docker compose exec minio mc ls local/`.
2. **Action:** `BucketRegistry` in `media-service` creates per-tenant buckets on first use. If a tenant was provisioned outside the normal flow, run the bootstrap endpoint:
   ```bash
   curl -X POST http://localhost:<media-port>/internal/buckets/bootstrap?tenant=<id>
   ```

## Continuous Integration (CI) is red

**Symptom:** GitHub Actions check on a Pull Request (PR) is red.

1. **First check:** which job? (build / unit test / Integration Test (IT) / SonarQube / CodeQL)
2. **Most common causes:**
   - No-zero-tests gate tripped — the changed service has no tests; add one.
   - Testcontainers timeout on cold Docker cache — re-run the job.
   - CodeQL flagged a new finding — fix or document a dismissal with reason.
3. **Action:** push a fix; do not skip hooks or merge with red CI.

---

## Production alert runbooks

These are linked from `runbook_url` annotations in [`deploy/observability/prometheus/rules/equitrack-slo.yml`](../../deploy/observability/prometheus/rules/equitrack-slo.yml). When Alertmanager pages, follow the matching section.

### `HighErrorRate` (`#http-5xx-surge`)

**Symptom:** 5xx rate > 0.1% over 5 min for a service.

1. **First check:** Grafana → "Service overview" dashboard → 5xx-by-endpoint panel. Is the surge on one endpoint or all?
2. **Likely causes:**
   - Bad deploy — check `kubectl rollout history deploy/<svc>`; if a rollout happened in the last 30 min, `kubectl rollout undo deploy/<svc>`.
   - Upstream dependency (Postgres / Kafka / Vault) degraded — check those services' health panels.
   - Schema-incompatible event on Kafka — check `DeadLetterTopicGrowth` alert.
3. **Action:** roll back the latest deploy if it's the suspect; otherwise open a P2 incident and start a trace dive (see [tracing.md](tracing.md)).
4. **Verification:** rate returns below SLO; no new 5xx in 5 min.

### `HighLatencyP95` / `GatewayLatencyP95` (`#latency-spike`)

**Symptom:** p95 > 500 ms (300 ms at gateway) over 10 min.

1. **First check:** Grafana → latency-by-endpoint heatmap. Concentrated on one endpoint?
2. **Likely causes:**
   - JVM GC pressure — check `jvm_gc_pause_seconds_max` on the service; if rising, bump heap (`-Xmx`) via `services.<name>.env` in values.yaml.
   - Slow query — check pg_stat_statements on Postgres for top-N by total_time.
   - N+1 query regression — find a trace from the slow endpoint in Tempo; expect ≤ 1 DB span per request.
3. **Action:** scale up replicas (`kubectl scale deploy/<svc> --replicas=N`) for short-term relief; profile and fix root cause.

### `KafkaConsumerLagHigh` (`#kafka-lag-spike`)

**Symptom:** Consumer lag > 1k for 10 min on a topic/group.

1. **First check:** which group is lagging? `kubectl exec -it <kafka-pod> -- kafka-consumer-groups.sh --bootstrap-server localhost:9092 --describe --all-groups`
2. **Likely causes:**
   - Consumer pods crashlooping — `kubectl get pods -l app.kubernetes.io/name=asset-audit-service`.
   - Slow downstream (Mongo write-amp under load).
   - Producer surge (load test, replay, batch import).
3. **Action:** scale consumer replicas (HPA target on Kafka lag — wire `keda` ScaledObject if not present); if a single poison message, see DLT runbook.

### `DeadLetterTopicGrowth` (`#dlt-growth`)

**Symptom:** Messages landing on `*.DLT` (asset-audit consumer error handler routed them after 3 retries).

1. **First check:** read one DLT message and the embedded `__exception__` header:
   ```bash
   kafka-console-consumer.sh --bootstrap-server kafka:9092 \
     --topic asset.lifecycle.events.v1.DLT --from-beginning --max-messages 1 \
     --property print.headers=true
   ```
2. **Likely causes:**
   - Producer schema drift not caught by contract tests (E2).
   - JSON deserialization failure on an old message replayed from offset 0.
   - Downstream constraint violation (e.g. FK to a tenant that was deleted).
3. **Action:** patch the consumer to handle the new shape OR fix the producer; once green, re-drive DLT via `kafka-console-producer.sh` piped to a small reposting script.

### `VaultSealedOrUnreachable` (`#vault-seal`)

**Symptom:** `vault_core_unsealed == 0` or metric absent for 2 min. Pods will start failing at next pod-start when Vault Agent can't fetch secrets.

1. **First check:** `kubectl get pods -n vault`; `vault status` (unsealed=false?).
2. **Likely causes:**
   - Vault pod restarted and is sealed pending unseal key submission.
   - Vault → Consul backend connectivity lost.
3. **Action:** unseal via the 3-of-5 unseal-key shards (held by named operators per the ops wiki). If Consul is down, fix that first.
4. **Verification:** new pods can come up; existing pods are unaffected (cached tokens valid for their TTL).

### `Postgres failover` (`#postgres-failover`)

**Symptom:** Primary unreachable; managed RDS triggers failover automatically.

1. **Expected:** ~30–60 s of write failures during failover; readers using the read endpoint are unaffected.
2. **Action during failover:** nothing — autoscaler will mark pods unready (D4 probes hit DB), traffic routes around them, app retries via Resilience4j (per ADR-005).
3. **After failover:** check that all services reconnected (`pg_stat_activity` shows expected connection counts).

---

For incident-response severity definitions and the on-call rotation, link out to the operations wiki (placeholder — owned outside this repo).
