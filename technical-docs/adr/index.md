# Architecture Decision Records

Each ADR captures a single architectural decision with its context, the choice made, the alternatives considered, and the consequences. ADRs are immutable once accepted — supersede with a new ADR rather than editing.

Format follows the Nygard template (Context / Decision / Status / Consequences).

| #       | Title                                                                          | Status   |
| ------- | ------------------------------------------------------------------------------ | -------- |
| [001](ADR-001-database-per-service.md)        | Database-per-service: dedicated schema per microservice                | Accepted |
| [002](ADR-002-kafka-integration-backbone.md)  | Apache Kafka as the cross-service integration backbone                 | Accepted |
| [003](ADR-003-vault-secrets.md)               | HashiCorp Vault for runtime secrets with Kubernetes-auth + dynamic DB creds | Accepted |
| [004](ADR-004-k8s-argocd-gitops.md)           | Kubernetes + Argo CD GitOps as canonical deployment; Compose for local only | Accepted |
| [005](ADR-005-resilience4j.md)                | Resilience4j for synchronous resilience patterns                       | Accepted |
| [006](ADR-006-outbox-debezium.md)             | Transactional outbox + Debezium CDC for reliable Kafka publication     | Accepted |
| [007](ADR-007-jwt-everywhere.md)              | JWT validation re-performed at every service, not only at the gateway  | Accepted |
| [008](ADR-008-istio-mtls.md)                  | Istio service mesh with `STRICT` mTLS for east-west traffic            | Accepted |
| [009](ADR-009-opentelemetry.md)               | OpenTelemetry as the single instrumentation standard                   | Accepted |
| [010](ADR-010-schema-registry.md)             | Schema Registry as the source of truth for Kafka event contracts       | Accepted |
| [011](ADR-011-signed-images.md)               | Signed, SBOM-attested container images verified at admission           | Accepted |
| [012](ADR-012-ltree-hierarchy.md) | Adjacency list + ltree materialized path for org hierarchy | Accepted |
| [013](ADR-013-jsonb-asset-schemas.md) | JSONB + per-tenant JSON Schema for dynamic asset attributes | Accepted |
| [014](ADR-014-cascading-rbac.md) | Cascading RBAC scoped by org subtree                       | Accepted |
| [015](ADR-015-postgis.md) | PostGIS for asset and admin-boundary geospatial queries           | Accepted |
| [016](ADR-016-offline-sync.md) | Offline sync via per-device Lamport op_id + LWW + audit recovery | Accepted |
| [017](ADR-017-organization-service.md) | Dedicated `organization-service` for tenancy + hierarchy | Accepted |
| [018](ADR-018-minio-object-store.md) | MinIO as the platform object store (bucket-per-service)  | Accepted |
| [019](ADR-019-variable-depth-hierarchy.md) | Per-tenant variable-depth hierarchy via `org_tier`   | Accepted |
