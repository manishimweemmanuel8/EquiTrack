# EquiTrack

Government asset ledger platform — a polyglot monorepo built around five Spring Boot microservices, an Angular admin dashboard, and a shared Docker-Compose infrastructure stack.

## Architecture

| Module                  | Role                                          | Port |
| ----------------------- | --------------------------------------------- | ---- |
| `gateway-service`       | Spring Cloud Gateway — edge router            | 18080 |
| `auth-service`          | Identity & authorization (JWT, OAuth2)        | 18081 |
| `asset-core-service`    | Asset lifecycle, registry, custody            | 18082 |
| `depreciation-engine`   | Valuation, depreciation, analytics            | 18083 |
| `asset-audit-service`   | Event-driven compliance & audit log           | 18084 |
| `organization-service`  | Tenants, hierarchy, asset templates (v2, planned) | 18085 |
| `asset-management-ui`   | Angular admin dashboard                       | 4200  |

> **v2 scope shift — multi-tenancy + dynamic hierarchy.** EquiTrack v2 introduces tenant isolation, a per-tenant **variable-depth** organisational tree (MINAGRI = 6 tiers, MTN = 3, Airtel = 10 — all driven by configuration, not code), tenant-defined asset schemas (JSON Schema + JSONB), cascading RBAC scoped by org subtree, PostGIS for assets and admin boundaries, MinIO as the platform object store, and an offline-first sync API contract for future mobile clients. The full design lives in [technical-docs/hierarchy-and-multitenancy.md](technical-docs/hierarchy-and-multitenancy.md), with ADRs 012–019 under [technical-docs/adr/](technical-docs/adr/).

> Host ports are shifted into the `1808x` / `1xxxx` ranges to avoid clashing with common local dev tooling (pgadmin on 8083, kafka-ui on 8082, etc.). Adjust freely if your environment is different.

## Shared infra (`docker-compose.yml`)

| Service   | Port  | Purpose                                  |
| --------- | ----- | ---------------------------------------- |
| Consul    | 8500  | Service discovery + non-secret config    |
| Vault     | 8200  | Secrets (DB creds, JWT keys)             |
| PostgreSQL| 5432  | Transactional store                      |
| MongoDB   | 27017 | Audit event store                        |
| Redis     | 6379  | Cache + rate-limiting                    |
| Kafka     | 9092  | Event bus (KRaft mode, no Zookeeper)     |
| Kafka UI  | 8090  | Browser-based Kafka inspector            |
| SonarQube | 19000 | Code-quality dashboard (Community)       |

## Quickstart

### Option A — Docker Compose (legacy)

```bash
# 1. Bring up shared infra
docker compose up -d

# 2. Build everything
mvn -q -DskipTests verify

# 3. Run a backend service (repeat per module)
mvn -pl auth-service spring-boot:run

# 4. Run the Angular UI
cd asset-management-ui && npm install && npm start
```

### Option B — Kubernetes (recommended)

The full stack (infra + apps) runs in a local Kind cluster via Kustomize. Manifests live under [deploy/k8s/](deploy/k8s/).

```bash
# 1. Create a local cluster
kind create cluster --name equitrack \
  --config <(echo 'kind: Cluster
apiVersion: kind.x-k8s.io/v1alpha4
nodes:
- role: control-plane
  extraPortMappings:
  - { containerPort: 30080, hostPort: 30080 }   # gateway
  - { containerPort: 30000, hostPort: 30000 }   # UI
  - { containerPort: 30900, hostPort: 30900 }   # sonarqube
  - { containerPort: 30890, hostPort: 30890 }   # kafka-ui')

# 2. Build & load app images into the cluster
for m in auth-service gateway-service asset-core-service asset-audit-service depreciation-engine; do
  docker build -f deploy/docker/java-service.Dockerfile --build-arg MODULE=$m -t equitrack/$m:latest .
  kind load docker-image equitrack/$m:latest --name equitrack
done
docker build -f deploy/docker/ui.Dockerfile -t equitrack/asset-management-ui:latest .
kind load docker-image equitrack/asset-management-ui:latest --name equitrack

# 3. Deploy
kubectl apply -k deploy/k8s/overlays/dev

# 4. Hit the gateway / UI
open http://localhost:30000        # Angular UI
curl http://localhost:30080/actuator/health
```

For production (cloud cluster with Ingress, ESO, HPA):

```bash
kubectl apply -k deploy/k8s/overlays/prod
```

## Tech stack

- **Java 21** + **Spring Boot 3.5** + **Spring Cloud 2025.0**
- **Maven** multi-module
- **Angular** (latest stable via `@angular/cli`)
- **HashiCorp Consul** — discovery + config
- **HashiCorp Vault** — secrets
- **PostgreSQL 17**, **MongoDB 8**, **Redis 7**, **Kafka 3.8 (KRaft)**

## Layout

```
.
├── gateway-service/
├── auth-service/
├── asset-core-service/
├── depreciation-engine/
├── asset-audit-service/
├── asset-management-ui/
├── technical-docs/
├── .github/workflows/
├── docker-compose.yml
└── pom.xml
```

See [technical-docs/](technical-docs/) for the architecture blueprint, product specification, and PostgreSQL schema.

## Code quality (SonarQube)

SonarQube Community is bundled in `docker-compose.yml` with its own Postgres.

```bash
# 1. Start Sonar (first boot takes ~30s while Elasticsearch initialises)
docker compose up -d sonarqube

# 2. Open http://localhost:19000  (default: admin / admin → forced password change)
#    My Account → Security → Generate Tokens → name "local-dev" → copy value
#    Save into .env as SONAR_TOKEN=...

# 3. Backend scan (all 5 services, aggregated JaCoCo coverage)
set -a && source .env && set +a
mvn -B verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar

# 4. UI scan (Vitest coverage via @angular/build:unit-test → lcov)
cd asset-management-ui
npm install
npm run test:ci
npm run sonar
```

Reports:
- Backend → http://localhost:19000/dashboard?id=equitrack
- UI      → http://localhost:19000/dashboard?id=equitrack-ui

### In CI

The workflow has dedicated `sonar-backend` and `sonar-ui` jobs that only run when the
`SONAR_HOST_URL` repository **variable** and `SONAR_TOKEN` repository **secret** are set:

- GitHub → Settings → Variables → New repository variable → `SONAR_HOST_URL`
- GitHub → Settings → Secrets   → New repository secret   → `SONAR_TOKEN`

Without these, the Sonar jobs are skipped and the rest of the pipeline runs unchanged.
