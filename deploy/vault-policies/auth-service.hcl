# Read-only access to the secrets that auth-service needs at runtime.
# Bound to the Kubernetes ServiceAccount `auth-service` via a Vault auth role.

path "secret/data/equitrack/auth-service/*" {
  capabilities = ["read"]
}

# Postgres dynamic credentials role
path "database/creds/equitrack-auth" {
  capabilities = ["read"]
}

# JWT signing keypair (KV v2)
path "secret/data/equitrack/jwt/signing" {
  capabilities = ["read"]
}
