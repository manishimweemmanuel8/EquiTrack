# Threat model (STRIDE)

Captured once, reviewed every quarter and before any new external trust boundary is added. Format is per-service: assets, trust boundaries, then the STRIDE pass.

External pen-test scheduled once a staging cluster is reachable; high/critical findings must be zero before GA.

## Conventions

- **External attacker** = unauthenticated traffic reaching the public ingress.
- **Tenant attacker** = an authenticated user of tenant A trying to read/write tenant B's data.
- **Insider** = a developer or operator with cluster credentials.
- **In-scope mitigations** are properties of the system as-built (or as-planned with the workstream tag — e.g. `[A2]`, `[C3]`).

---

## gateway-service

**Assets:** JWT validation results; routing config; rate-limit counters.

**Trust boundaries:** Public internet → ingress → gateway → in-cluster services.

| STRIDE | Threat                                              | Mitigation                                                                                  |
| ------ | --------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| S      | Spoofed JWT (HS256 secret leaked)                   | RS256 + JWKS, secret never on disk `[A2]`. Key rotation via Vault KV `[C3]`.                |
| T      | Tampered request body                               | Mutual TLS to backends in-cluster (planned with NetworkPolicy + mTLS sidecar — follow-up).  |
| R      | Repudiation of admin actions                        | Every authenticated request logged with `user_id`, `tenant_id`, `trace_id` MDC `[D2]`.      |
| I      | Token theft via XSS in UI                           | HttpOnly + SameSite=Lax cookies on session; CSP header set on every response `[A4]`.        |
| D      | DoS via auth burst                                  | Rate-limit at gateway, Redis-backed `[A3]`. `auth-burst.js` SLO gate in CI `[E3]`.          |
| E      | Bypass of public-prefix allowlist                   | Explicit string matching, no regex; unit-tested in `GatewayJwtTests` `[A2]`.                |

## auth-service

**Assets:** RSA signing private key; user table; refresh tokens.

| STRIDE | Threat                                              | Mitigation                                                                                  |
| ------ | --------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| S      | Impersonation via forged Keycloak sub               | OIDC redirect with PKCE; no client-supplied sub `[A1]`. Dev `/token` removed.               |
| T      | Tampered refresh token                              | Refresh tokens are random 32-byte UUIDs, single-use, rotated on consume.                    |
| R      | Account takeover hidden in noise                    | Every `/login`, `/refresh`, `/logout` row written to `audit_events` (MongoDB) — kept 13 mo. |
| I      | Plain passwords in DB                               | BCrypt(10).                                                                                 |
| I      | OIDC `state` replay                                 | `OidcStateStore` consumes on success and on expiry; TTL 5 min.                              |
| D      | Brute force on `/login`                             | Per-user lock after 5 failures × 15 min. Future: rate-limit by IP at gateway `[A3]`.        |
| E      | Privilege escalation by editing token claims        | RS256 signature checked at gateway; mutated claims fail verification.                       |

## asset-core-service

**Assets:** asset register; PostGIS locations; outbox events.

| STRIDE | Threat                                                   | Mitigation                                                                                   |
| ------ | -------------------------------------------------------- | -------------------------------------------------------------------------------------------- |
| S      | Cross-tenant read via direct repo call                   | Hibernate `tenantFilter` enforced on every query (multitenancy.md); IT verifies isolation.   |
| T      | Schema-incompatible attribute payload                    | Asset attributes validated against tenant JSON Schema (`JsonSchemaValidationService`).       |
| R      | Asset change without provenance                          | Outbox event on every lifecycle change; consumed by asset-audit-service.                     |
| I      | Bulk export by a field officer                           | RBAC scope-roots cap subtree visibility (ADR-014).                                           |
| D      | Slow PostGIS query DoS                                   | Composite GIST indexes on `(tenant_id, geom)`; pg_stat_statements alerting `[D3]`.           |
| E      | Bypass of role check via direct REST call                | `@PreAuthorize` enforced before service-layer reads.                                         |

## asset-audit-service

**Assets:** audit_events (Mongo), DLT topic, compliance PDF export.

| STRIDE | Threat                                                    | Mitigation                                                                                  |
| ------ | --------------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| S      | Forged event injected on the Kafka topic                  | NetworkPolicy: only asset-core can produce to the topic `[C1]`. Future: SASL/SCRAM on Kafka. |
| T      | Audit record deleted to cover tracks                      | Mongo collection role grants `insert`+`find` only; deletes only via the GDPR script `[F3]`. |
| R      | "It wasn't me" — user repudiates an action                | Every event carries `user_id`, `tenant_id`, `trace_id`, `at`, `__ip__`.                     |
| I      | Compliance export leaks across tenants                    | `ComplianceExportService` requires `tenant_id` claim; tested.                               |
| D      | Producer flood (load test or replay)                      | `DefaultErrorHandler + DLT` ensures one poison message doesn't stop the consumer `[B3]`.    |
| E      | Worker pod altered to skip writes                         | Image signed via cosign; admission controller blocks unsigned `[C5]`.                       |

## media-service

**Assets:** asset photos / custody proofs in MinIO.

| STRIDE | Threat                                                    | Mitigation                                                                                  |
| ------ | --------------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| S      | Forged presigned URL                                      | MinIO HMAC of credentials + object key; can't be crafted without the secret.                |
| T      | Mutating an existing object                               | Bucket versioning enabled by Bitnami chart (`minio.versioning: true`) — follow-up.          |
| R      | Object uploaded but not linked to an asset (orphan)       | `asset_pictures` row written *before* presign issued; nightly orphan-sweep CronJob.         |
| I      | Cross-tenant object read                                  | Bucket prefix per tenant; presigned-URL signing checks `X-Tenant-Id` against requested key. |
| D      | Upload of huge files                                      | Presigned PUT capped at 10 MB; gateway body-size 11 MB.                                     |
| E      | Browser uploads malware                                   | Out of scope server-side; UI restricts to `image/*` MIME. Add AV scan on prod — follow-up.  |

## Cross-cutting

- **Insider risk:** Vault tokens are namespaced by ServiceAccount; cluster admins still hold final root keys. Two-person rule on Vault unseal-key shards.
- **Data at rest:** managed Postgres + Mongo enforce KMS-encrypted storage; MinIO bucket-level SSE-S3.
- **Data in transit:** ingress TLS via cert-manager `[C2]`; in-cluster mesh-mTLS planned but not in MVP.
- **Supply chain:** all images cosign-signed, SBOMs attached, Trivy gate on HIGH/CRITICAL `[C5]`.

## Next reviews

- After A3 (Redis rate limit) lands — re-evaluate D for auth-service.
- After mTLS sidecar adoption — re-evaluate T for in-cluster traffic.
- After external pen-test — fold all findings back into this doc.
