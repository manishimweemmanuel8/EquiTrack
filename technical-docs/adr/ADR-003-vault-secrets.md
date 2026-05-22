# ADR-003 — HashiCorp Vault for secrets

**Status:** Accepted

## Context
Static secrets in env vars or ConfigMaps leak through logs, snapshots, and Git. EquiTrack needs short-lived DB credentials, MinIO S3 creds ([[ADR-018]]), and JWT signing keys with rotation.

## Decision
HashiCorp Vault is the secrets authority. Services authenticate via Kubernetes-auth (ServiceAccount JWT → Vault role → token). DB credentials issued dynamically with TTLs (24h prod, 1h staging). Static seed secrets only in dev compose.

## Alternatives
- Sealed Secrets — rejected: static, no dynamic creds.
- AWS Secrets Manager — rejected: cloud-coupling against on-prem targets.

## Consequences
- (+) Compromised credentials self-expire.
- (+) Audit trail of every secret read.
- (−) Vault becomes a critical dependency; HA cluster required in prod.
