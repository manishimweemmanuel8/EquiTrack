# cert-manager bootstrap

```bash
# 1. Install cert-manager once per cluster
helm repo add jetstack https://charts.jetstack.io
helm install cert-manager jetstack/cert-manager -n cert-manager --create-namespace --set installCRDs=true

# 2. Apply ClusterIssuers
kubectl apply -f cluster-issuer.yaml

# 3. The EquiTrack chart references the issuer via:
#    values.yaml > ingress.tls.issuer: letsencrypt-prod
```

Staging issuer is for dev clusters — Let's Encrypt has aggressive rate limits on prod, so test cert issuance with staging first.
