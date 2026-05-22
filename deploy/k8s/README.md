# EquiTrack on Kubernetes

This directory is the Kubernetes manifestation of the design in
[../../technical-docs/architecture-blueprint.md](../../technical-docs/architecture-blueprint.md).
The blueprint is the **target** architecture; what's here today is the **MVP**
that replaces `docker-compose.yml` for both local (Kind) and cloud deployments.

## Verification (last run)

```
$ kind create cluster --name equitrack --config kind-equitrack.yaml
$ kubectl apply -k deploy/k8s/overlays/dev
$ kubectl -n equitrack get pods
# → 16 pods scheduled, 5 Spring services + UI all 1/1 Running
$ curl http://localhost:30080/actuator/health     → {"status":"UP"}
$ curl -I http://localhost:30000                  → HTTP/1.1 200 OK
$ kubectl exec consul-0 -- curl -s http://localhost:8500/v1/catalog/services
# → asset-audit-service, asset-core-service, auth-service,
#   depreciation-engine, gateway-service all registered
```

## Layout

```
deploy/
├── docker/                  # Phase 1 — containers (blueprint §7.3)
│   ├── java-service.Dockerfile     # one image per Spring module (MODULE build-arg)
│   ├── ui.Dockerfile               # Angular → nginx
│   └── nginx.conf
└── k8s/
    ├── base/                # Phase 2 — common manifests
    │   ├── infra/                  # consul, vault, postgres, mongo, redis, kafka
    │   └── apps/                   # 5 Spring services + UI
    └── overlays/
        ├── dev/             # Kind: NodePort, dev Vault, sonar + kafka-ui, dev creds
        └── prod/            # Cloud: Ingress + TLS, HPA, ESO, replicas=2
```

## How the MVP maps to the blueprint

| Blueprint § | Target | Delivered today (MVP) | Gap |
| --- | --- | --- | --- |
| §5 / §6.1 — System Context | K8s-native deployment, CDN → WAF → Istio → Gateway | K8s Deployments + Services, NodePort (dev) / Ingress (prod). No CDN, no WAF. | Add CDN + WAF in prod overlay; cert-manager already wired. |
| §6.1 — Edge security | Istio ingress + mTLS `STRICT` east-west | Plain ClusterIP; no service mesh | **PLANNED** in blueprint too. Bolt on Istio/Linkerd later. |
| §6.2 — Service catalogue (5 backends + UI) | One Deployment per service, HPA, PDB, NetworkPolicy, OTel SDK | One Deployment + Service per backend; HPA on gateway + asset-core in `prod` | Missing: PDB, NetworkPolicy, OTel SDK wiring. |
| §6.2 — Service discovery | "Kubernetes DNS + ConfigMap + Vault" (Consul retained until replacement lands) | Consul KV + discovery retained (matches blueprint's interim note) | Replace Consul with K8s DNS + ConfigMap when services drop the dependency. |
| §6.4 — Kafka event backbone | KRaft, 3 brokers, tiered storage, schema registry, retry + DLQ | Single-broker KRaft StatefulSet (dev); blueprint prod target = 3-broker. No schema registry. | `overlays/prod` needs `replicas: 3` Kafka, schema registry, retry/DLQ topics. |
| §6.5 — Database-per-service | Dedicated cluster per service (CloudNativePG / Mongo Operator / Redis Operator) | One shared `postgres` StatefulSet for all Postgres-backed services; one `mongo`; one `redis` | Biggest divergence. Path forward: split into `auth-db`, `asset-core-db`, `depreciation-db` StatefulSets (or operators in cloud overlay). |
| §7.1 — Secrets via Vault + K8s auth | Vault HA, K8s auth method, dynamic DB creds | Vault dev-mode + seed Job (dev); External Secrets Operator with token auth (prod) | Switch to Vault `kubernetes` auth + ServiceAccount-bound roles; enable dynamic DB creds. |
| §7.1 — Image signing (cosign) + admission | Signed images, SBOMs, Kyverno/OPA verification | Plain `docker build` + GHCR push in CI | Add `cosign sign` + Kyverno verify policy. |
| §7.2 — Reliability (PDB, topology-spread, multi-AZ) | PDB per service, topology-spread across ≥ 3 AZs | None | Add to base manifests once cloud overlay targets a real cluster. |
| §7.3 — GitOps via Argo CD | `kubectl apply` only via Argo CD | `kubectl apply -k` from CI workflow | Replace deploy job with Argo CD `Application` manifests. |
| §7.3 — Helm charts | One chart per service under `/deploy/charts/` | Kustomize base + overlays | Equivalent power; convert to Helm only if blueprint mandate hardens. |
| §7.4 — Observability (OTel → Prom/Loki/Tempo/Grafana) | OTel SDK in every service; ServiceMonitors; Grafana dashboards | Spring Boot Actuator endpoints exposed; no OTel collector | Add OTel collector DaemonSet + ServiceMonitors + Grafana stack as a separate overlay. |
| §7.5 — KEDA on Kafka lag | KEDA scaler on consumer lag | HPA on CPU only | Add KEDA + `ScaledObject` for `asset-audit-service`. |

## Items that already match the blueprint

- ✅ **One image per service**, multi-stage build, non-root user (§7.3 packaging).
- ✅ **Readiness + liveness probes** wired to Spring Boot Actuator endpoints (§7.2).
- ✅ **Hybrid Vault + ConfigMap** for secrets/config (§7.1).
- ✅ **Spring services unchanged** — they already used `${CONSUL_HOST}` / `${VAULT_HOST}` env overrides, so the move from compose to K8s required *zero* code changes (blueprint §7.3 "developer loop" intent preserved).
- ✅ **Two overlays (dev / prod)** mirroring blueprint's `dev → staging → prod` GitOps promotion model.

## Local quickstart

```bash
kind create cluster --name equitrack --config /tmp/kind-equitrack.yaml   # ports 30080/30000/30900/30890

# Build the 6 images and load them
for m in auth-service gateway-service asset-core-service asset-audit-service depreciation-engine; do
  docker build -f deploy/docker/java-service.Dockerfile --build-arg MODULE=$m -t equitrack/$m:latest .
  kind load docker-image equitrack/$m:latest --name equitrack
done
docker build -f deploy/docker/ui.Dockerfile -t equitrack/asset-management-ui:latest .
kind load docker-image equitrack/asset-management-ui:latest --name equitrack

kubectl apply -k deploy/k8s/overlays/dev

# Watch
kubectl -n equitrack get pods -w
```

## Next steps toward blueprint parity

Ordered by ROI:

1. **Split the data tier** into one StatefulSet per Spring service (`auth-db`, `asset-core-db`, `depreciation-db`). Application code change is one URL per `application.yml`.
2. **Add PodDisruptionBudgets + topology-spread** in base.
3. **OTel collector + ServiceMonitors** as a new overlay (`overlays/observability`).
4. **Argo CD** — replace the GHA `deploy` job with an `Application` CR.
5. **Schema registry + retry/DLQ topics** alongside Kafka.
6. **Istio install + `PeerAuthentication: STRICT`** once the above are stable.
