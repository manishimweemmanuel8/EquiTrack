# ADR-022: Vault Agent Injector for runtime secrets

- **Status:** Accepted
- **Date:** 2026-05-27
- **Builds on:** ADR-003 (Vault for secrets)

## Context

ADR-003 established Vault as the secret store. Sprint 0–1 wired services to read static secrets via `spring-cloud-starter-vault-config` at boot, with env-var fallbacks defaulted to `equitrack` / `dev-secret-…`. Two gaps:

1. Defaults shipped to prod by accident are catastrophic — credentials live in committed YAML.
2. Static creds rotated annually at best. Postgres compromise can't be cleanly contained without rotation taking effect within minutes.

## Decision

- **Vault Agent Injector** sidecar renders required secrets into `/vault/secrets/<name>` on pod start. Pods that can't reach Vault never become ready.
- **Database credentials via Vault's DB dynamic engine** (`database/creds/equitrack-<service>`) — TTL 1 h, max 24 h. Each pod gets its own credential pair and Vault rotates them transparently.
- **JWT signing keypair in KV v2** at `secret/equitrack/jwt/signing` (`private_pem`, `public_pem`, `kid`). Only `auth-service` has read access; gateway never holds the private key (it validates via JWKS — ADR-007 amended by A2).
- **Application defaults removed from `application.yml`** — Spring fails fast at config load if env isn't set. Compose still wires defaults for local dev (that's the dev orchestrator's job).
- **Per-service Vault policies** under [`deploy/vault-policies/`](../../deploy/vault-policies/), bound to Kubernetes service accounts of the same name via Vault's K8s auth method.

Helm template ([`templates/_helpers.tpl`](../../deploy/helm/equitrack/templates/_helpers.tpl)) renders the `vault.hashicorp.com/agent-inject-*` annotations per service.

## Consequences

- ✅ Zero secrets in Git. Removal of the dev-default block in `application.yml` makes a misconfigured prod deploy crash on start, not silently use `equitrack/equitrack`.
- ✅ Database compromise contained: any leaked cred expires in ≤ 1 h.
- ✅ Auth-service JWT key rotation = update the KV entry + restart pods. Gateway picks up the new `kid` via JWKS without coordination.
- ⚠️ Vault availability becomes a hard dependency for pod-start. Vault HA + Consul-backed storage + the `VaultSealedOrUnreachable` alert (D3) are part of the deal.
- ⚠️ The container needs to `source /vault/secrets/db.env` before `exec java …`. Helm `deployment.yaml` command stanza must wrap the JVM start — small wrapper not yet committed (follow-up).

## Alternatives considered

- **Sealed Secrets:** rejected — encrypted-at-rest in Git but not rotating; also leaks the entire ciphertext per change.
- **External Secrets Operator + AWS Secrets Manager:** valid for cloud-only deployments; rejected here because Vault is already adopted (ADR-003) and supports the dynamic-DB use case more cleanly on-prem.
- **Static K8s Secrets:** rejected — same rotation problem; also stored base64-only in etcd unless KMS encryption is configured.
