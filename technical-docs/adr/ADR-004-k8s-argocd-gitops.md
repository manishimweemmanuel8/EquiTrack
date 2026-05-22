# ADR-004 — Kubernetes + Argo CD GitOps as canonical deployment

**Status:** Accepted

## Context
EquiTrack targets multi-environment deployments (dev / staging / prod, with optional cluster-per-tenant in v3). Manual `kubectl apply` does not scale and erodes auditability.

## Decision
Kubernetes is the production runtime. Manifests live under `deploy/k8s/` as Kustomize bases + per-environment overlays. Argo CD reconciles the cluster from Git: a merge to `main` is the deploy. Local-only workflow stays on `docker-compose.yml`.

## Alternatives
- Helm charts only — rejected: weaker overlay model for multi-env.
- Pure imperative `kubectl` — rejected: no audit, no drift detection.

## Consequences
- (+) Git is the source of truth for cluster state.
- (+) Rollback = revert commit.
- (−) Argo CD bootstrapping is an extra moving part.
