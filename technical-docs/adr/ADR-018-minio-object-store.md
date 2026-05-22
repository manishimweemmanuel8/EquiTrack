# ADR-018 — MinIO as the Platform Object Store

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [architecture-blueprint.md §6.7](../architecture-blueprint.md), [hierarchy-and-multitenancy.md §7](../hierarchy-and-multitenancy.md) |

## Context

EquiTrack v2 has five distinct object-storage workloads: asset photos and document attachments, audit Merkle anchors, Kafka tiered-storage cold segments, OpenTelemetry cold log/trace archive, and per-tenant asset-template attachments. All five want an S3-compatible API, lifecycle policies, versioning, and server-side encryption. The deployment target ranges from Kubernetes-on-cloud (where managed S3 exists) to on-prem clusters for regulated public-sector tenants (where it does not).

## Decision

Adopt **MinIO** as the canonical platform object store:

- 4-node distributed mode with EC:4 erasure coding (two parity blocks).
- **Bucket-per-service** — no shared buckets or shared key prefixes across services.
- Vault issues short-lived S3 access keys via the AWS secrets engine pointed at MinIO's STS endpoint; workloads authenticate to Vault via Kubernetes ServiceAccount tokens.
- SSE-S3 at rest with keys rotated via Vault transit; TLS in transit; NetworkPolicy restricts ingress to in-mesh workloads.
- Pre-signed PUT/GET URLs for direct client uploads/downloads — bytes do not traverse the JVM tier.
- Lifecycle rules tier objects older than 90 d to an external S3-compatible cold tier where the customer provides one.

## Alternatives Considered

- **Per-service blob columns in Postgres / GridFS in Mongo.** Operationally simple at small scale but blows up backup size, kills replication throughput, and prevents direct client upload. Hard fail at field-photo workloads.
- **Directly use cloud-provider S3.** Excellent in cloud-native deployments but breaks dev-laptop parity and on-prem regulated deployments. We use cloud S3 only as the *cold tier* behind MinIO lifecycle rules.
- **Ceph / SeaweedFS.** Either would work; MinIO has the lowest operational complexity for an S3 API surface and the best ergonomics with Vault dynamic credentials.

## Consequences

- **Positive.** One object-storage surface for all five workloads; works identically on a developer laptop, a Kubernetes cluster, or an air-gapped on-prem deployment; integrates cleanly with the existing Vault + Kubernetes-auth pattern.
- **Negative.** One more stateful platform component to operate alongside Postgres, Mongo, Kafka, Redis, and Vault. Justified by the workload count consolidated onto it.
- **Capacity planning.** Erasure coding gives 50 % usable storage on a 4-node cluster — sizing must account for this from day one.
