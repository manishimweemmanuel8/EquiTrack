# ADR-003 — HashiCorp Vault for secrets

**Status:** Accepted

## Context
Static secrets in env vars or compose files leak through logs, snapshots, and Git. EquiTrack needs short-lived DB credentials, MinIO S3 creds ([[ADR-018]]), and JWT signing keys with rotation.

## Decision
HashiCorp Vault is the secrets authority. Services authenticate via **AppRole** — `role_id` / `secret_id` injected through compose secrets or environment, exchanged for a short-lived Vault token at startup. DB credentials issued dynamically with TTLs (24h prod, 1h staging). Static seed secrets only in dev compose.

## Alternatives
- Sealed Secrets — rejected: static, no dynamic creds.
- AWS Secrets Manager — rejected: cloud-coupling against on-prem targets.

## Consequences
- (+) Compromised credentials self-expire.
- (+) Audit trail of every secret read.
- (−) Vault becomes a critical dependency; an HA Vault deployment is required in prod.
