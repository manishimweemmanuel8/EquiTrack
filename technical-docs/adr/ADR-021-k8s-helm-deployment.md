# ADR-021: Kubernetes + Helm as the production deployment target

- **Status:** Accepted
- **Date:** 2026-05-27

## Context

Sprint 0–1 shipped only `docker-compose.{yml,prod.yml}`. A single-host compose deployment cannot satisfy: independent scaling per service, rolling deploys with zero downtime, replicated stateful infra, network-level tenant isolation, pod-level secrets, or HPA driven by load.

## Decision

Adopt **Kubernetes** as the production runtime and a **single umbrella Helm chart** at `deploy/helm/equitrack/` as the deployment artifact.

- One templated `Deployment + Service + HPA + PDB + ServiceMonitor + NetworkPolicy` per service driven by the `services` map in `values.yaml`.
- Stateful infra (Postgres, Mongo, Kafka, Redis, MinIO) is **opt-in via `infra.<x>.inCluster: true`** which pulls in Bitnami subcharts (Chart.yaml dependencies). Production uses managed equivalents (`values-prod.yaml`).
- Ingress via NGINX Ingress + cert-manager (ADR not separated; see [`deploy/k8s/cert-manager/`](../../deploy/k8s/cert-manager/)).

## Consequences

- ✅ One artifact (`helm install equitrack`) brings up the whole platform; `values-prod.yaml` flips it to managed-infra mode.
- ✅ NetworkPolicy denies all cross-service traffic by default, with named allowlists per service — defense-in-depth on top of JWT-based auth.
- ✅ ServiceMonitor pulls Prometheus into the loop automatically; the SLO rules + dashboards travel with the chart.
- ⚠️ Two-tier complexity — operators now need to know Helm + K8s + Bitnami subchart values, not just Compose.
- ⚠️ The bundled subcharts are dev-grade defaults (single PV, no HA tuning). Real production should use managed services, full stop.

## Alternatives considered

- **Kustomize:** rejected — repetitive per-service overlay duplication, no parameter abstraction.
- **Pure raw manifests + ArgoCD with Jsonnet:** considered. Cleaner for GitOps but raises the bar for contributors. Helm wins on familiarity.
- **One chart per service:** rejected — version skew across charts becomes painful; a single chart pins the whole platform release.
