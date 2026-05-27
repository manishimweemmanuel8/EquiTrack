# Vault policies

Per-service policies. Apply each via:

```bash
vault policy write equitrack-<service> deploy/vault-policies/<service>.hcl
```

Bind each policy to a Kubernetes ServiceAccount of the same name via the Vault Kubernetes auth method:

```bash
vault write auth/kubernetes/role/<service> \
  bound_service_account_names=<service> \
  bound_service_account_namespaces=equitrack \
  policies=equitrack-<service> ttl=1h
```

Helm renders the matching `vault.hashicorp.com/role: <service>` annotation on the pod via `equitrack.vaultAnnotations` in [`_helpers.tpl`](../helm/equitrack/templates/_helpers.tpl).

## Secret layout (KV v2 mount `secret/`)

```
secret/equitrack/jwt/signing
  ├─ private_pem
  ├─ public_pem
  └─ kid
secret/equitrack/<service>/db
  ├─ username
  └─ password           # only for services not using Vault DB dynamic engine
```

## Database dynamic engine

Roles configured in `database/`:

- `equitrack-auth` → `auth` schema
- `equitrack-asset-core` → `asset_core` schema
- `equitrack-org` → `org` schema
- `equitrack-depreciation` → `depreciation` schema

TTL 1h, max 24h. Rotated by Vault on each pod start.
