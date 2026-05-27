# Deployment

EquiTrack is **Docker-Compose-native**. One declarative stack file describes both infrastructure and applications. There is no Kubernetes, no Helm, no Argo. This is intentional — see [Architectural Decision Record (ADR)-001](../adr/ADR-001-database-per-service.md) for the broader topology rationale.

| Environment | Compose file(s)                                     | Notes                                              |
| ----------- | --------------------------------------------------- | -------------------------------------------------- |
| Local dev   | `docker-compose.yml`                                | What contributors run.                             |
| Production  | `docker-compose.yml` + `docker-compose.prod.yml`    | Prod overlay: image tags, resource caps, no Sonar. |

## Topology

```mermaid
flowchart LR
  client([Client / Browser])
  proxy[[Reverse proxy<br/>TLS termination]]
  gw[[gateway-service<br/>:18080]]

  subgraph apps[Application tier]
    auth[[auth-service<br/>:18081]]
    core[[asset-core<br/>:18082]]
    dep[[depreciation<br/>:18083]]
    audit[[asset-audit<br/>:18084]]
    org[[organization<br/>:18085]]
    media[[media-service]]
    ui[[ui :4200]]
  end

  subgraph infra[Infrastructure]
    pg[(PostgreSQL)]
    mongo[(MongoDB)]
    redis[(Redis)]
    kafka{{Kafka KRaft}}
    consul[(Consul)]
    vault[(Vault)]
    minio[(MinIO)]
    keycloak[(Keycloak)]
    otel{{OTel collector}}
  end

  client --> proxy --> gw
  gw --> auth & core & dep & audit & org & media
  ui --> gw

  auth --> pg
  core --> pg
  dep --> pg
  org --> pg
  audit --> mongo
  media --> minio

  apps -. publishes / consumes .-> kafka
  apps -. config .-> consul
  apps -. secrets .-> vault
  apps -. OIDC .-> keycloak
  apps -. traces+metrics .-> otel
```

## Bringing the stack up

```bash
docker compose up -d                                  # local dev
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d   # prod overlay
```

Verify:

```bash
docker compose ps
curl http://localhost:18080/actuator/health
```

## Building service images

Each service builds from a shared multi-stage Dockerfile parameterised by `MODULE`:

```bash
for m in auth-service gateway-service asset-core-service asset-audit-service \
         depreciation-engine organization-service media-service; do
  docker build -f deploy/docker/java-service.Dockerfile \
               --build-arg MODULE=$m \
               -t equitrack/$m:$(git rev-parse --short HEAD) .
done

docker build -f deploy/docker/ui.Dockerfile \
             -t equitrack/asset-management-ui:$(git rev-parse --short HEAD) .
```

Tag-and-push to your registry, then update the image tags in `.env` consumed by `docker-compose.prod.yml`.

## Configuration model

| Source     | What lives there                                | How services read it                              |
| ---------- | ----------------------------------------------- | ------------------------------------------------- |
| Consul     | Non-secret config (feature flags, Uniform Resource Locators — URLs, ports) | `bootstrap.yml` per service           |
| Vault      | Secrets (Database (DB) creds, JSON Web Token (JWT) signing keys, MinIO Security Token Service — STS) | `bootstrap.yml` + Vault Spring Cloud integration  |
| `.env`     | Image tags, host ports, environment name        | Docker Compose substitution                       |
| Compose    | Topology, resource limits, healthchecks         | `docker-compose*.yml`                             |

Secrets never live on disk in plaintext outside developer machines (see [ADR-003](../adr/ADR-003-vault-secrets.md)).

## Scaling

Horizontal scale via compose:

```bash
docker compose up -d --scale asset-core-service=3
```

All application services are stateless on the write path. Sticky sessions are not required — JWTs carry identity end-to-end ([ADR-007](../adr/ADR-007-jwt-everywhere.md)).

For multi-host, the same stack file promotes to Docker Swarm without rewriting.

## Rolling updates

```bash
docker compose pull          # fetch new image tag from .env
docker compose up -d         # rolling recreate per service
```

Compose recreates one service at a time, respecting `depends_on` healthchecks.

## Rollback

```bash
# Update .env to previous image tag
docker compose up -d
```

Database rollbacks are forward-only via additional Flyway migrations; never edit a previously applied `V<N>__*.sql`.

## Reference

- Canonical compose file: [`docker-compose.yml`](../../docker-compose.yml)
- Production overlay: [`docker-compose.prod.yml`](../../docker-compose.prod.yml)
- Service Dockerfile: [`deploy/docker/java-service.Dockerfile`](../../deploy/docker/java-service.Dockerfile)
- UI Dockerfile: [`deploy/docker/ui.Dockerfile`](../../deploy/docker/ui.Dockerfile)
- Reverse proxy: [`deploy/docker/nginx.conf`](../../deploy/docker/nginx.conf)
