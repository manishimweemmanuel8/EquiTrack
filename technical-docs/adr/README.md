# Architecture Decision Records (ADRs)

Each Architectural Decision Record (ADR) captures a single architectural decision with its context, the choice made, the alternatives considered, and the consequences. ADRs are immutable once accepted — supersede with a new ADR rather than editing.

Format follows the Nygard template (Context / Decision / Status / Consequences).

| #       | Title                                                                          | Status   |
| ------- | ------------------------------------------------------------------------------ | -------- |
| [001](ADR-001-database-per-service.md)        | Database-per-service: dedicated schema per microservice                | Accepted |
| [002](ADR-002-kafka-integration-backbone.md)  | Apache Kafka as the cross-service integration backbone                 | Accepted |
| [003](ADR-003-vault-secrets.md)               | HashiCorp Vault for runtime secrets with AppRole auth + dynamic Database (DB) creds | Accepted |
| [005](ADR-005-resilience4j.md)                | Resilience4j for synchronous resilience patterns                       | Accepted |
| [006](ADR-006-outbox-debezium.md)             | Transactional outbox + Debezium Change Data Capture (CDC) for reliable Kafka publication | Accepted |
| [007](ADR-007-jwt-everywhere.md)              | JSON Web Token (JWT) validation re-performed at every service, not only at the gateway | Accepted |
| [009](ADR-009-opentelemetry.md)               | OpenTelemetry as the single instrumentation standard                   | Accepted |
| [010](ADR-010-schema-registry.md)             | Schema Registry as the source of truth for Kafka event contracts       | Accepted |
| [012](ADR-012-ltree-hierarchy.md) | Adjacency list + label tree (ltree) materialized path for org hierarchy | Accepted |
| [013](ADR-013-jsonb-asset-schemas.md) | JSON Binary (JSONB) + per-tenant JavaScript Object Notation (JSON) Schema for dynamic asset attributes | Accepted |
| [014](ADR-014-cascading-rbac.md) | Cascading Role-Based Access Control (RBAC) scoped by org subtree | Accepted |
| [015](ADR-015-postgis.md) | PostgreSQL Geographic Information System extension (PostGIS) for asset and admin-boundary geospatial queries | Accepted |
| [016](ADR-016-offline-sync.md) | Offline sync via per-device Lamport op_id + Last-Writer-Wins (LWW) + audit recovery | Accepted |
| [017](ADR-017-organization-service.md) | Dedicated `organization-service` for tenancy + hierarchy | Accepted |
| [018](ADR-018-minio-object-store.md) | MinIO as the platform object store (bucket-per-service)  | Accepted |
| [019](ADR-019-variable-depth-hierarchy.md) | Per-tenant variable-depth hierarchy via `org_tier`   | Accepted |
| [020](ADR-020-oidc-redirect.md) | OIDC Authorization-Code + PKCE replaces dev `/token` | Accepted |
| [021](ADR-021-k8s-helm-deployment.md) | Kubernetes + single umbrella Helm chart as the prod deployment artifact | Accepted |
| [022](ADR-022-vault-agent-injector.md) | Vault Agent Injector + DB dynamic engine for runtime secrets | Accepted |
| [023](ADR-023-loki-logs.md) | Loki + Promtail + JSON logs with `trace_id`/`tenant_id` MDC | Accepted |
