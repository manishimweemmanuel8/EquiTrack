# Architectural Decision Record (ADR)-018 — MinIO as the Platform Object Store

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [architecture-blueprint.md §6.7](../architecture/blueprint.md), [hierarchy-and-multitenancy.md §7](../architecture/multitenancy.md) |

## Context

EquiTrack v2 has five distinct object-storage workloads: asset photos and document attachments, audit Merkle anchors, Kafka tiered-storage cold segments, OpenTelemetry cold log/trace archive, and per-tenant asset-template attachments. All five want an S3-compatible Application Programming Interface (API), lifecycle policies, versioning, and server-side encryption. The deployment target ranges from cloud hosts (where managed S3 exists) to on-prem hosts for regulated public-sector tenants (where it does not), all running the same Docker Compose stack.

## Decision

Adopt **MinIO** as the canonical platform object store:

- Single-node mode in dev / small installs; promotable to a 4-node distributed deployment (Erasure Coding EC:4, two parity blocks) when capacity demands it.
- **Bucket-per-service** — no shared buckets or shared key prefixes across services.
- Vault issues short-lived S3 access keys via the AWS secrets engine pointed at MinIO's Security Token Service (STS) endpoint; workloads authenticate to Vault via AppRole credentials injected through compose secrets.
- Server-Side Encryption with S3-managed keys (SSE-S3) at rest with keys rotated via Vault transit; Transport Layer Security (TLS) in transit; MinIO listens only on the internal compose network so only stack services can reach it.
- Pre-signed PUT/GET Uniform Resource Locators (URLs) for direct client uploads/downloads — bytes do not traverse the Java Virtual Machine (JVM) tier.
- Lifecycle rules tier objects older than 90 d to an external S3-compatible cold tier where the customer provides one.

## Alternatives Considered

- **Per-service blob columns in Postgres / GridFS in Mongo.** Operationally simple at small scale but blows up backup size, kills replication throughput, and prevents direct client upload. Hard fail at field-photo workloads.
- **Directly use cloud-provider S3.** Excellent in cloud-native deployments but breaks dev-laptop parity and on-prem regulated deployments. We use cloud S3 only as the *cold tier* behind MinIO lifecycle rules.
- **Ceph / SeaweedFS.** Either would work; MinIO has the lowest operational complexity for an S3 API surface and the best ergonomics with Vault dynamic credentials.

## Consequences

- **Positive.** One object-storage surface for all five workloads; works identically on a developer laptop, a cloud host, or an air-gapped on-prem host; integrates cleanly with the existing Vault + AppRole pattern.
- **Negative.** One more stateful platform component to operate alongside Postgres, Mongo, Kafka, Redis, and Vault. Justified by the workload count consolidated onto it.
- **Capacity planning.** When promoted to distributed mode, erasure coding gives 50 % usable storage on a 4-node deployment — sizing must account for this before scaling out.

## Sprint 8 Addendum (2026-05-26)

- **Buckets created this sprint.** `asset-pictures` (asset photos uploaded at registration) and `custody-proofs` (mandatory proof-of-handover photo on custody transfer acceptance). Audit-evidence, template-archive, and cold-tier buckets are deferred.
- **Vault AWS secrets engine role.** `aws/creds/media-service-s3` issues short-lived MinIO access keys to `media-service`. The service caches the issued credentials, schedules a refresh at 70% of the lease Time To Live (TTL), and rebuilds the MinIO client transparently. Static credentials remain available behind `minio.vault-enabled=false` for local dev / docker-compose.
- **Pre-signed URL endpoints.** `POST /media/{bucket}/presigned-upload` (15 min PUT) and `GET /media/{bucket}/presigned/{key}` (10 min GET). Browser clients use these so that bytes bypass the JVM. Multipart upload at `POST /media/{bucket}/objects` is retained for service-to-service callers and offline-sync replay.
- **Path layout change.** `/media/objects/...` is replaced by `/media/{bucket}/objects/...`. Callers must specify the bucket slug. The gateway route definition is unchanged (prefix-strip on `/api/media/**`).
