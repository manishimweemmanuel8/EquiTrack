# equitrack — Helm chart

Single umbrella chart that fans out a `Deployment + Service + HPA + PDB + ServiceMonitor + NetworkPolicy` per service driven by entries in `values.yaml > services`.

## Scope of this chart (workstream C1)

- Workload templating for every backend service + UI
- Ingress with cert-manager TLS (gateway + UI hosts)
- Prometheus Operator `ServiceMonitor` per service
- Vault Agent Injector annotation hooks (workstream C3 fills in the `vault.hashicorp.com/agent-inject-template-*` blobs)
- Per-service NetworkPolicy (deny-all + named allowlist)

## Not yet wired (intentional)

- Stateful infra (`infra.*.inCluster: true` chooses bundled StatefulSet — chart for Bitnami Postgres/Mongo/Kafka/MinIO/Redis is a follow-on; production should set `inCluster: false` and point at managed services).
- Vault `agent-inject-template-*` annotations for DB creds + RSA JWT PEM — these come in C3.
- HPA on memory + custom metrics (Kafka lag).
- PSP/PodSecurity admission.

## Quickstart (kind)

```bash
helm install equitrack deploy/helm/equitrack \
  --set global.image.tag=$(git rev-parse --short HEAD) \
  --set infra.postgres.inCluster=true
```

Smoke test:

```bash
kubectl rollout status deploy/gateway-service
kubectl port-forward svc/gateway-service 18080:8080
curl localhost:18080/actuator/health
```
