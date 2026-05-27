# Sprint 1 Demo Script

Goal: a tenant admin signs in, sees only their org tree, and provisions a user — and cross-tenant isolation is provably enforced.

## 0. Prerequisites

- Docker Desktop running.
- Java Development Kit (JDK) 21 + Maven on PATH.
- Node + npm on PATH for the User Interface (UI).

## 1. Start infrastructure + services

```bash
docker compose up -d postgres kafka keycloak     # infra
mvn -DskipTests install                          # build all modules
# Run each service in its own terminal:
mvn -pl auth-service          spring-boot:run    # :18081
mvn -pl organization-service  spring-boot:run    # :18085
mvn -pl gateway-service       spring-boot:run    # :18080
cd asset-management-ui && npm ci && npx ng serve # :4200, proxies /api → :18080
```

Sanity:

```bash
curl -s http://localhost:18080/actuator/health | jq .
curl -s http://localhost:18085/actuator/health | jq .
curl -s http://localhost:18081/actuator/health | jq .
```

## 2. Seed two tenants + a root tier each

```bash
ACME=$(uuidgen)
GLOBEX=$(uuidgen)

# Tenant creation is unscoped (no X-Tenant-Id required on /tenants).
curl -s -X POST http://localhost:18080/api/org/tenants \
  -H 'Content-Type: application/json' \
  -d "{\"code\":\"acme\",\"displayName\":\"Acme Corp\"}"

curl -s -X POST http://localhost:18080/api/org/tenants \
  -H 'Content-Type: application/json' \
  -d "{\"code\":\"globex\",\"displayName\":\"Globex Inc\"}"

# Note the returned `id` for each tenant — substitute below.
ACME_ID=<paste>
GLOBEX_ID=<paste>
```

Mint two EquiTrack JSON Web Tokens (JWTs) via `POST /api/auth/token` (Keycloak realm export at [deploy/keycloak/realm-export.json](../../deploy/keycloak/realm-export.json) provisions the matching test users `admin-acme` / `admin-globex` when Keycloak boots; Sprint 1 accepts the verified sub directly in the request body):

```bash
ACME_TOKEN=$(curl -s -X POST http://localhost:18080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d "{\"keycloakSub\":\"kc-acme\",\"email\":\"admin@acme.test\",\"displayName\":\"Acme Admin\",\"tenantId\":\"$ACME_ID\"}" \
  | jq -r .token)

GLOBEX_TOKEN=$(curl -s -X POST http://localhost:18080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d "{\"keycloakSub\":\"kc-globex\",\"email\":\"admin@globex.test\",\"displayName\":\"Globex Admin\",\"tenantId\":\"$GLOBEX_ID\"}" \
  | jq -r .token)
```

Add a tier + a root node for each tenant (gateway extracts `X-Tenant-Id` from the JWT and forwards it):

```bash
TIER_A=$(curl -s -X POST "http://localhost:18080/api/org/tenants/$ACME_ID/tiers" \
  -H "Authorization: Bearer $ACME_TOKEN" -H 'Content-Type: application/json' \
  -d '{"depth":1,"code":"country","label":"Country","allowSkip":false}' | jq -r .id)

curl -s -X POST http://localhost:18080/api/org/org-nodes \
  -H "Authorization: Bearer $ACME_TOKEN" -H 'Content-Type: application/json' \
  -d "{\"tierId\":\"$TIER_A\",\"code\":\"rw\",\"name\":\"Rwanda (Acme)\"}"

TIER_B=$(curl -s -X POST "http://localhost:18080/api/org/tenants/$GLOBEX_ID/tiers" \
  -H "Authorization: Bearer $GLOBEX_TOKEN" -H 'Content-Type: application/json' \
  -d '{"depth":1,"code":"country","label":"Country","allowSkip":false}' | jq -r .id)

curl -s -X POST http://localhost:18080/api/org/org-nodes \
  -H "Authorization: Bearer $GLOBEX_TOKEN" -H 'Content-Type: application/json' \
  -d "{\"tierId\":\"$TIER_B\",\"code\":\"ug\",\"name\":\"Uganda (Globex)\"}"
```

## 3. Browser demo

1. Open http://localhost:4200 in a normal window. Sign in with `kc-acme` / `admin@acme.test` / `Acme Admin` / `$ACME_ID`. Set subtree root `rw` and reload — tree shows only Acme's `rw` node.
2. Open http://localhost:4200 in an **incognito window**. Sign in with `kc-globex` and `$GLOBEX_ID`. Set subtree root `ug` and reload — tree shows only Globex's `ug` node. Try `rw` — empty.
3. Pick the Rwanda node in the first window, fill the "Provision user" form, submit. Reload — the user appears in the session list.

Take screenshots of both browsers side by side for the recording.

## 4. Cross-tenant isolation gate (Command-Line Interface — CLI)

```bash
# Acme token requesting Globex's subtree — must return [] (filter hides it).
curl -s "http://localhost:18080/api/org/org-nodes?root=ug" \
  -H "Authorization: Bearer $ACME_TOKEN" | jq .
# Expect: []
```

## 5. Continuous Integration (CI) gate

```bash
mvn -q verify
# Expect: BUILD SUCCESS. The three critical tests are:
#   organization-service: OrgHierarchyTests.cross_tenant_filter_hides_other_tenants_data
#   organization-service: OrgHierarchyTests.move_subtree_rewrites_all_descendant_paths_atomically
#   auth-service:         AuthFlowTests.scope_root_enforcement_rejects_out_of_scope_path
#   gateway-service:      GatewayJwtTests.valid_token_propagates_x_tenant_id_to_downstream
```

Sprint is done when (a) `mvn verify` green on CI, (b) the cross-tenant isolation curl returns `[]`, and (c) the incognito browser comparison is recorded.
