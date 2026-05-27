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
5. **If recurring:** open an issue with logs; consider promoting to ADR if the failure exposes a topology gap.

## Database migration failed

**Symptom:** Service exits at startup with `FlywayException`.

1. **First check:** inspect the failing migration filename in the log.
2. **Action:**
   - **Do not** edit the failed `V<N>__*.sql` if it has already been applied elsewhere.
   - Add `V<N+1>__fix_<name>.sql` that rolls forward.
   - For a local-only DB, you can `docker compose down -v` and start over.
3. **Verification:** `docker compose up -d <service>` succeeds; check `flyway_schema_history` table.

## Kafka consumer lag is climbing

**Symptom:** Grafana panel `Kafka Consumer Lag` exceeds threshold for a consumer group.

1. **First check:** which topic? Which consumer? Open Kafka UI at `http://localhost:8090`.
2. **Likely causes:**
   - Consumer pod down or restarting in a crash loop.
   - DLQ filling (poison message).
   - Burst producer load.
3. **Action:**
   - If crash loop: see "Service is unhealthy".
   - If poison message: inspect DLQ, decide to replay or drop per [contracts/README.md](../contracts/README.md) governance.
   - If burst: `docker compose up -d --scale <consumer-service>=N`.
4. **Verification:** lag returns to baseline within 10 minutes.

## Cross-tenant data leaking suspected

**Symptom:** an audit query returns rows whose `tenant_id` differs from the authenticated user's tenant.

> **Severity: CRITICAL.** This is a Class-A bug per [P7 in product/specification.md](../product/specification.md). Treat as a security incident.

1. **First action:** rotate JWTs (force re-issue) on the affected service; consider a maintenance banner.
2. **Investigate:**
   - Was the `tenantFilter` enabled on the session? (`HibernateTenantFilterAspect` log)
   - Was the controller method `@Transactional` so the filter binds to the same session?
   - Was the request a raw SQL bypass?
3. **Action:** add a failing integration test reproducing the leak; ship the fix; backfill an audit query to enumerate leaked rows.
4. **Postmortem:** required. Blameless.

## Depreciation run produced different numbers

**Symptom:** golden-file test fails; auditors report `DepreciationRun` re-execution diverges from historic outputs.

> **Severity: HIGH.** Violates [P4 in product/specification.md](../product/specification.md).

1. **First check:** `ChecksumService` output for the run.
2. **Likely causes:**
   - Calculator code changed without bumping `methodVersion`.
   - Asset inputs mutated (cost, salvage, useful life) after the run.
   - Timezone or rounding-mode drift in JVM.
3. **Action:** freeze code; reproduce locally; identify the divergent line; backfill a corrected run with a new `runId` and `supersedes` link to the original.

## Token validation failing on every service

**Symptom:** every service returns 401 simultaneously.

1. **First check:** is Keycloak healthy? `docker compose logs keycloak`.
2. **Likely causes:**
   - JWT signing key rotated; services still cache the old JWKS.
   - Clock skew between services and Keycloak.
3. **Action:**
   - Restart services to refresh JWKS cache.
   - Verify host time sync (NTP).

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

## CI is red

**Symptom:** GitHub Actions check on a PR is red.

1. **First check:** which job? (build / unit test / IT / SonarQube / CodeQL)
2. **Most common causes:**
   - No-zero-tests gate tripped — the changed service has no tests; add one.
   - Testcontainers timeout on cold Docker cache — re-run the job.
   - CodeQL flagged a new finding — fix or document a dismissal with reason.
3. **Action:** push a fix; do not skip hooks or merge with red CI.

---

For incident-response severity definitions and the on-call rotation, link out to the operations wiki (placeholder — owned outside this repo).
