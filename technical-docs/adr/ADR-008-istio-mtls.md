# ADR-008 — Istio service mesh with STRICT mTLS

**Status:** Accepted

## Context
East-west traffic carries tenant data and audit events. Plaintext between pods is an exposure if a node is compromised or a Pod is misconfigured.

## Decision
Istio is the service mesh. `PeerAuthentication` in `STRICT` mode enforces mTLS for all in-cluster traffic. Identity certificates are issued by Istio CA and rotated automatically. `AuthorizationPolicy` resources allow-list service-to-service calls.

## Alternatives
- Linkerd — viable alternative; chose Istio for richer policy + better Argo CD ecosystem maturity in our target environments.
- No mesh, app-level mTLS — rejected: prohibitive maintenance.

## Consequences
- (+) Workload identity + transport encryption with no app code.
- (+) Pairs with [[ADR-007]] for layered authn (mTLS = service, JWT = user).
- (−) Mesh upgrades are non-trivial; control plane is another HA dependency.
