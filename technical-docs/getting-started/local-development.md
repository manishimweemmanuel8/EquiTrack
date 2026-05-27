# Local Development

This guide takes you from a fresh checkout to a running stack with seeded data.

## 1. Prerequisites

| Tool           | Version     | Verify                |
| -------------- | ----------- | --------------------- |
| Java Development Kit (JDK) | 21 | `java -version`          |
| Maven          | 3.9+        | `mvn -v`              |
| Node.js        | 20+         | `node -v`             |
| npm            | 10+         | `npm -v`              |
| Docker         | 24+         | `docker -v`           |
| Docker Compose | v2 (plugin) | `docker compose version` |

Memory: allocate at least **8 GB** to the Docker engine. The infrastructure stack runs ~12 containers including Kafka and SonarQube.

## 2. Bring up the shared infrastructure

```bash
docker compose up -d
```

This starts the services listed below on the host. Shifted into the `1808x` / `1xxxx` ranges to avoid clashes with common dev tooling.

| Container   | Host port | Purpose                                  |
| ----------- | --------- | ---------------------------------------- |
| Consul      | 8500      | Service discovery + non-secret config    |
| Vault       | 8200      | Secrets (dev mode, root token in compose)|
| PostgreSQL  | 5432      | Transactional store (one Database — DB per service) |
| MongoDB     | 27017     | Audit event store                        |
| Redis       | 6379      | Cache + rate-limiting                    |
| Kafka       | 9092      | Event bus (Kafka Raft — KRaft mode)      |
| Kafka User Interface (UI) | 8090 | Browser-based Kafka inspector       |
| MinIO       | 9000/9001 | Object store (asset photos, custody proofs) |
| Keycloak    | 8180      | OpenID Connect (OIDC) provider (dev realm seeded) |
| SonarQube   | 19000     | Code quality dashboard                   |

Check liveness:

```bash
docker compose ps
docker compose logs -f gateway   # tail any service
```

## 3. Build all backend modules

```bash
mvn -q -DskipTests verify
```

This compiles all eight reactor modules: `shared-domain`, `gateway-service`, `auth-service`, `organization-service`, `asset-core-service`, `asset-audit-service`, `depreciation-engine`, `media-service`.

Run the full test suite (unit + Testcontainers integration tests):

```bash
mvn -q verify
```

> **Tip:** integration tests pull ephemeral Postgres / MinIO containers via Testcontainers. First run takes a few minutes; subsequent runs are fast thanks to image caching.

## 4. Run a single backend service

```bash
mvn -pl auth-service spring-boot:run
```

The service reads Consul for non-secret config and Vault for credentials. Both default to localhost endpoints from compose.

## 5. Run the Angular UI

```bash
cd asset-management-ui
npm ci
npm start
```

Open [http://localhost:4200](http://localhost:4200). The dev server proxies `/api/**` to `gateway-service` on `18080` per [proxy.conf.json](../../asset-management-ui/proxy.conf.json).

## 6. Seed demo data (optional)

```bash
./scripts/seed-sprint1.sh
```

This provisions two demo tenants and prints two JSON Web Tokens (JWTs) you can use to log in.

## 7. Useful Uniform Resource Locators (URLs) once everything is up

| URL                                        | What                              |
| ------------------------------------------ | --------------------------------- |
| http://localhost:4200                      | Angular admin dashboard           |
| http://localhost:18080/actuator/health     | Gateway health                    |
| http://localhost:18081/swagger-ui.html     | Auth-service Swagger UI           |
| http://localhost:18085/swagger-ui.html     | Organization-service Swagger UI   |
| http://localhost:8090                      | Kafka UI                          |
| http://localhost:8500                      | Consul UI                         |
| http://localhost:8200                      | Vault UI (token: `root` in dev)   |
| http://localhost:9001                      | MinIO console                     |
| http://localhost:8180                      | Keycloak admin (`admin`/`admin`)  |
| http://localhost:19000                     | SonarQube (after first scan)      |

## 8. Tearing down

```bash
docker compose down            # stop containers, keep volumes
docker compose down -v         # nuke volumes (fresh start)
```

## Troubleshooting

| Symptom                                          | Likely cause / fix                                                         |
| ------------------------------------------------ | -------------------------------------------------------------------------- |
| `docker compose up` hangs on Kafka health        | Kafka KRaft needs ~30 s. Wait or `docker compose logs kafka`.              |
| `BindException` on 5432 / 6379 / 9092            | Local Postgres / Redis / Kafka already running. Stop it or remap the port. |
| Maven build fails with `module not found`        | Run `mvn -q install` from repo root first (shared-domain must install).    |
| Angular `npm start` says Cross-Origin Resource Sharing (CORS) error | Gateway is not up, or proxy.conf.json port doesn't match.   |
| Integration tests can't pull Postgres image      | Docker daemon not running or no internet on first run.                     |
| SonarQube container restarts                     | Allocate more Random Access Memory (RAM) to Docker (≥ 6 GB for Sonar alone). |
