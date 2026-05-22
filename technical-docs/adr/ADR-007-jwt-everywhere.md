# ADR-007 — JWT validated at every service, not only at the gateway

**Status:** Accepted

## Context
Validating JWTs only at the edge means any internal call (lateral movement, misconfigured route, mesh policy lapse) bypasses authn. EquiTrack assumes zero-trust east-west.

## Decision
Every service runs `spring-boot-starter-oauth2-resource-server` and validates JWT signature, expiry, issuer, and required claims (`tenant_id`, `scope_roots[]`) on every request. Gateway adds rate limiting and JWT-shape rejection but is not the trust boundary. The signing key (JWKS) is fetched from Keycloak.

## Alternatives
- Edge-only validation — rejected: violates zero-trust.
- mTLS-only between services — accepted as additional layer ([[ADR-008]]) but does not authenticate the *user*, only the service.

## Consequences
- (+) Defense in depth; no service trusts its caller.
- (+) Tenant + scope claims are available everywhere for [[ADR-014]] RBAC.
- (−) Per-request JWT parse cost (mitigated by JWKS caching).
