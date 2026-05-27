# Contributing to EquiTrack

Thank you for your interest in contributing. This document covers the practical workflow for getting changes into the codebase.

## Prerequisites

- **Java Development Kit (JDK) 21** (Temurin recommended)
- **Maven 3.9+**
- **Node.js 20+** and **npm 10+** (for the Angular User Interface — UI)
- **Docker** and **Docker Compose v2** (for local infrastructure)

## Getting started

```bash
# Clone
git clone git@github.com:manishimweemmanuel8/EquiTrack.git
cd EquiTrack

# Bring up shared infrastructure (Postgres, Mongo, Redis, Kafka, Consul, Vault, MinIO, Keycloak)
docker compose up -d

# Build all backend modules and run their unit tests
mvn -q verify

# Install and run the Angular UI
cd asset-management-ui
npm ci
npm start
```

See [technical-docs/getting-started/](technical-docs/getting-started/) for a deeper walkthrough.

## Development workflow

1. **Create a feature branch** off `main`:
   ```bash
   git checkout -b feat/short-description
   ```
2. **Make your changes**, keeping commits focused and atomic.
3. **Add or update tests.** Every backend service has a no-zero-tests gate enforced in Continuous Integration (CI).
4. **Run the full local check before pushing:**
   ```bash
   mvn -q verify
   cd asset-management-ui && npm run build && npm run test:ci
   docker compose config -q
   ```
5. **Push and open a pull request** against `main`. CI runs build, unit tests, SonarQube (if configured), and CodeQL.

## Commit message conventions

We follow [Conventional Commits](https://www.conventionalcommits.org/):

```
<type>(<scope>): <short summary>

<optional body>

<optional footer>
```

Common types:

| Type        | Use for                                              |
| ----------- | ---------------------------------------------------- |
| `feat`      | A new feature or capability                          |
| `fix`       | A bug fix                                            |
| `refactor`  | A code change that neither fixes a bug nor adds a feature |
| `docs`      | Documentation-only changes                           |
| `test`      | Adding or correcting tests                           |
| `chore`     | Build, tooling, or dependency updates                |
| `perf`      | Performance improvements                             |

Scope examples: `auth-service`, `asset-core`, `ui`, `deps`, `infra`.

## Code style

- **Java:** follow standard Spring Boot conventions. Use records for Data Transfer Objects (DTOs) where appropriate. Prefer constructor injection.
- **TypeScript / Angular:** follow the Angular style guide. Use signals and standalone components for new code.
- **Structured Query Language (SQL) migrations:** Flyway-style, monotonically increasing `V<N>__description.sql` in each service's `src/main/resources/db/migration/`.

SonarQube and CodeQL run on every push; address findings before merge.

## Pull request checklist

- [ ] Branch is up to date with `main`
- [ ] All tests pass locally (`mvn -q verify`, `npm run test:ci`)
- [ ] New code has tests
- [ ] New public Application Programming Interfaces (APIs) are documented in the relevant OpenAPI spec under `technical-docs/contracts/openapi/`
- [ ] Architectural changes have an Architectural Decision Record (ADR) under `technical-docs/adr/`
- [ ] No secrets or credentials committed (Vault is the source of truth)

## Reporting bugs

Open an issue with a clear reproduction, the commit SHA, and what you expected vs. what happened. For security-sensitive reports, see [SECURITY.md](SECURITY.md) instead.

## Code of conduct

Be respectful and constructive. Assume good faith. Disagreements are resolved on technical merits documented in ADRs.
