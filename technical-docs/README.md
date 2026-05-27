# EquiTrack Technical Documentation

> **Start here if you're new.** → [getting-started/](getting-started/) walks you through prerequisites, a one-command local stack, and a guided tour of the repository.

This directory is the engineering source of truth for EquiTrack. Product, architectural, contract, and operational documents live here. Code lives one level up.

| Field         | Value                                                |
| ------------- | ---------------------------------------------------- |
| Maintainer    | Platform Architecture                                |
| Project state | Sprint 1 complete · Sprint 2 in progress             |
| Last reviewed | 2026-05-27                                           |
| Status board  | [STATUS.md](STATUS.md)                               |

---

## Reading order

| When you want to...                                          | Read                                                                              |
| ------------------------------------------------------------ | --------------------------------------------------------------------------------- |
| Run the stack locally for the first time                     | [getting-started/local-development.md](getting-started/local-development.md)      |
| Understand where each file lives and why                     | [getting-started/repository-tour.md](getting-started/repository-tour.md)          |
| See per-module status, test coverage, and next milestones    | [STATUS.md](STATUS.md)                                                            |
| Understand the system's architecture and runtime topology    | [architecture/blueprint.md](architecture/blueprint.md)                            |
| Understand multi-tenancy, dynamic hierarchy, asset schemas   | [architecture/multitenancy.md](architecture/multitenancy.md)                      |
| Understand the product, personas, and accounting rules       | [product/specification.md](product/specification.md)                              |
| See what's shipped, in progress, and planned per sprint      | [delivery/implementation-plan.md](delivery/implementation-plan.md)                |
| Understand any architectural decision and its alternatives   | [adr/README.md](adr/README.md)                                                    |
| Find an inter-service Application Programming Interface (API) or event schema | [contracts/README.md](contracts/README.md)                                       |
| Deploy or operate the stack                                  | [operations/deployment.md](operations/deployment.md)                              |
| Investigate a runtime issue                                  | [operations/runbooks.md](operations/runbooks.md)                                  |
| Understand observability (metrics, logs, traces, dashboards) | [operations/observability.md](operations/observability.md)                        |

---

## Directory map

```
technical-docs/
├── README.md                          ← you are here (index + reading order)
├── STATUS.md                          ← per-module status dashboard
├── getting-started/                   ← onboarding for new contributors
│   ├── README.md                      ← 5-minute orientation
│   ├── local-development.md           ← prerequisites + one-command stack
│   └── repository-tour.md             ← where everything lives and why
├── architecture/                      ← how the system is built
│   ├── blueprint.md                   ← C4 contexts, services, data flow, NFRs
│   ├── multitenancy.md                ← variable-depth hierarchy, dynamic schemas, RBAC
│   └── schema.sql                     ← legacy seed schema (now superseded by per-service Flyway)
├── product/                           ← what the system must do
│   └── specification.md               ← personas, accounting rules, acceptance criteria
├── contracts/                         ← inter-service interfaces (governed)
│   ├── README.md                      ← contract governance + versioning
│   ├── openapi/                       ← OpenAPI 3.1 specs, one per service
│   └── events/                        ← JSON Schema for every Kafka topic
├── adr/                               ← architectural decision records
│   ├── README.md                      ← index of all ADRs
│   └── ADR-NNN-*.md                   ← one immutable decision per file
├── operations/                        ← deploy, observe, troubleshoot
│   ├── deployment.md                  ← docker-compose deployment model
│   ├── observability.md               ← Actuator, Prometheus, Grafana, OpenTelemetry
│   └── runbooks.md                    ← per-service start/stop/troubleshoot
├── delivery/                          ← living delivery state
│   ├── implementation-plan.md         ← sprint-by-sprint progress
│   └── demos/                         ← recorded sprint demos
└── assets/
    └── diagrams/                      ← Mermaid sources + exported PNGs
```

---

## Conventions

- **Status tags** — every architectural section in [architecture/blueprint.md](architecture/blueprint.md) carries `IMPLEMENTED` / `SCAFFOLDED` / `PLANNED`. Match these tags when you write new sections.
- **Architectural Decision Records (ADRs) are immutable** — supersede with a new ADR rather than editing. The [ADR index](adr/README.md) tracks status (Accepted / Superseded).
- **Contracts are source of truth** — services validate their own implementations against the pre-written OpenAPI specs in [contracts/openapi/](contracts/openapi/) and Kafka payloads against [contracts/events/](contracts/events/). Update the contract first; let Continuous Integration (CI) break the implementation; then fix.
- **Diagrams** — prefer Mermaid (renders natively on GitHub). Place source in the doc itself; export PNG to [assets/diagrams/](assets/diagrams/) only if it's referenced from multiple places.
- **Cross-references** — use relative markdown links. Section deep-links use the rendered slug (`#5-cascading-rbac`).
