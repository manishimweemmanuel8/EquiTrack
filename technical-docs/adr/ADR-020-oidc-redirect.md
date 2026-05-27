# ADR-020: OIDC Authorization-Code Flow with PKCE

- **Status:** Accepted
- **Date:** 2026-05-27
- **Supersedes:** Sprint 1 dev-only `POST /token` (now removed)

## Context

The Sprint 1 auth path accepted a Keycloak `sub` in the request body of `POST /token` and trusted the caller to have already verified it. This was explicit dev scaffolding and not acceptable for production: anyone who can reach the auth service can impersonate any user.

## Decision

Replace `/token` with a true OAuth 2.0 Authorization-Code flow against Keycloak, with PKCE (S256) enforced for the SPA client.

- `GET /api/auth/oidc/authorize?redirectAfter=…` — auth-service generates `state` + `code_verifier`, stashes them under TTL, and 302s the browser to Keycloak's `/auth` endpoint with `code_challenge`.
- Keycloak authenticates the user (its own login UI, including any MFA) and redirects back to the UI at `/auth/callback?code&state`.
- UI POSTs `{code, state}` to `POST /api/auth/oidc/callback`.
- auth-service exchanges the code at Keycloak's token endpoint with the cached `code_verifier`, verifies the returned ID token against Keycloak's JWKS, looks up or auto-provisions the local `AppUser` from `sub`, and mints an EquiTrack JWT + refresh token.

The EquiTrack JWT is the bearer used downstream — Keycloak tokens are not propagated past auth-service. This preserves the ability to carry custom claims (`tenant_id`, `scope_roots`, `roles`) without relying on Keycloak protocol mappers for every claim type.

## Consequences

- ✅ No more trust-the-client. The only way to obtain an EquiTrack JWT is via a flow Keycloak signed off on.
- ✅ PKCE protects against authorization-code interception on the public client.
- ⚠️ The `OidcStateStore` is in-memory (`ConcurrentHashMap`) — fine for a single auth-service replica, fails for multi-replica because state set on one pod can't be consumed on another. **Follow-up:** swap to Redis once A3 has it.
- ⚠️ Keycloak users need a `tenant_id` user-attribute mapped into the ID token as a top-level claim (protocol mapper added to the `equitrack-ui` client in the realm export). Tenant onboarding must populate this attribute, otherwise callback fails with 401.
- Seed scripts that used `/token` (`scripts/seed-sprint1.sh`) are now broken; they must move to using the Keycloak Admin API or a profile-gated dev bootstrap endpoint.

## Alternatives considered

- **Implicit flow:** rejected — deprecated by OAuth 2.0 BCP, tokens leak via URL fragment.
- **Direct grant (`password` grant):** rejected — bypasses Keycloak's MFA + brute-force protection.
- **Validate Keycloak access tokens directly at the gateway:** considered but rejected. Coupling every downstream claim to a Keycloak protocol mapper is operationally rigid; the indirection of minting our own JWT lets us keep `scope_roots` / `roles` policy decisions in EquiTrack code.
