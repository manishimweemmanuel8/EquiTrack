# Getting Started with EquiTrack

Five-minute orientation for new contributors.

## What is EquiTrack?

A fixed-asset lifecycle and depreciation platform built as a polyglot monorepo: six Spring Boot 3.5 microservices on Java 21, one Angular 21 admin User Interface (UI), a shared Docker Compose infrastructure stack, and an event backbone on Kafka. It's designed for organisations that need an independently auditable trail of every asset event — acquisition, transfer, revaluation, depreciation, and disposal.

For the full architectural picture, jump to [../architecture/blueprint.md](../architecture/blueprint.md).

## Where do I start?

| Goal                                                | Go to                                                                                |
| --------------------------------------------------- | ------------------------------------------------------------------------------------ |
| **Run it locally** (one command)                    | [local-development.md](local-development.md)                                         |
| **Understand the layout** (where files live)        | [repository-tour.md](repository-tour.md)                                             |
| **See what's done and what's next**                 | [../STATUS.md](../STATUS.md)                                                         |
| **Understand the architecture**                     | [../architecture/blueprint.md](../architecture/blueprint.md)                         |
| **Understand the product domain**                   | [../product/specification.md](../product/specification.md)                           |
| **Understand multi-tenancy and hierarchy**          | [../architecture/multitenancy.md](../architecture/multitenancy.md)                   |
| **Understand a design decision**                    | [../adr/README.md](../adr/README.md)                                                 |
| **Submit a change** (Pull Request — PR workflow)    | [../../CONTRIBUTING.md](../../CONTRIBUTING.md)                                       |

## What you'll need on your machine

- **Java Development Kit (JDK) 21** (Temurin recommended)
- **Maven 3.9+**
- **Node.js 20+** and **npm 10+**
- **Docker** and **Docker Compose v2**
- ~8 GB free Random Access Memory (RAM) (the full compose stack is dense — Postgres, Mongo, Redis, Kafka, Consul, Vault, MinIO, Keycloak, SonarQube)

## The shortest possible "I want to see it work"

```bash
git clone git@github.com:manishimweemmanuel8/EquiTrack.git
cd EquiTrack
docker compose up -d
mvn -q -DskipTests verify
cd asset-management-ui && npm ci && npm start
# Open http://localhost:4200
```

If that fails, the longer-form [local-development.md](local-development.md) explains each prerequisite, port, and seed step.
