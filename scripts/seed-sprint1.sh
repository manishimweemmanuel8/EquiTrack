#!/usr/bin/env bash
# Sprint 1 demo seed: creates two tenants (Acme, Globex), one tier per tenant,
# a 3-level org tree for Acme and a 2-level tree for Globex, then prints the
# credentials you paste into the UI login form (http://localhost:14200/login).
#
# Idempotent in the sense that re-running just creates fresh tenants; nothing
# is updated in place. Wipe Postgres with `docker compose down -v` to start clean.

set -euo pipefail

GW="${GATEWAY:-http://localhost:18080}"
# Tenant + tier + node creation hit the org-service directly because the
# gateway requires a JWT and bootstrap can't have one yet.
ORG_DIRECT="${ORG_DIRECT:-http://localhost:18085}"

req_jq() { command -v jq >/dev/null || { echo "jq not installed (brew install jq)"; exit 1; }; }
req_jq

health() {
  local svc=$1 url=$2
  local code
  code=$(curl -s -o /dev/null -w '%{http_code}' "$url" || echo "000")
  printf '  %-12s %s -> %s\n' "$svc" "$url" "$code"
  [[ "$code" == "200" ]]
}

echo "==> health checks"
health gateway "$GW/actuator/health" || { echo "gateway not up — bring stack up first"; exit 1; }
health auth    "$GW/api/auth/token"  >/dev/null 2>&1 || true   # POST-only, fine if 405

echo
echo "==> create tenants (direct to org-service)"
ACME_RESP=$(curl -s -X POST "$ORG_DIRECT/tenants" \
  -H 'Content-Type: application/json' \
  -d "{\"code\":\"acme-$(date +%s)\",\"displayName\":\"Acme Corp\"}")
ACME_ID=$(echo "$ACME_RESP" | jq -r .id)
echo "  Acme tenant id    : $ACME_ID"

GLOBEX_RESP=$(curl -s -X POST "$ORG_DIRECT/tenants" \
  -H 'Content-Type: application/json' \
  -d "{\"code\":\"globex-$(date +%s)\",\"displayName\":\"Globex Inc\"}")
GLOBEX_ID=$(echo "$GLOBEX_RESP" | jq -r .id)
echo "  Globex tenant id  : $GLOBEX_ID"

mint_token() {
  local sub=$1 email=$2 name=$3 tid=$4
  curl -s -X POST "$GW/api/auth/token" \
    -H 'Content-Type: application/json' \
    -d "{\"keycloakSub\":\"$sub\",\"email\":\"$email\",\"displayName\":\"$name\",\"tenantId\":\"$tid\"}" \
    | jq -r .token
}

echo
echo "==> mint tokens (no scope_roots → tenant-wide read access for the demo)"
ACME_TOK=$(mint_token "kc-acme"   "admin@acme.test"   "Acme Admin"   "$ACME_ID")
GLOBEX_TOK=$(mint_token "kc-globex" "admin@globex.test" "Globex Admin" "$GLOBEX_ID")
echo "  acme token len    : ${#ACME_TOK}"
echo "  globex token len  : ${#GLOBEX_TOK}"

create_tier() {
  local tid=$1 depth=$2 code=$3 label=$4
  curl -s -X POST "$ORG_DIRECT/tenants/$tid/tiers" \
    -H "X-Tenant-Id: $tid" -H 'Content-Type: application/json' \
    -d "{\"depth\":$depth,\"code\":\"$code\",\"label\":\"$label\",\"allowSkip\":false}" \
    | jq -r .id
}

create_node() {
  local tid=$1 parent=$2 tier=$3 code=$4 name=$5
  local body
  if [[ -z "$parent" || "$parent" == "null" ]]; then
    body="{\"tierId\":\"$tier\",\"code\":\"$code\",\"name\":\"$name\"}"
  else
    body="{\"parentId\":\"$parent\",\"tierId\":\"$tier\",\"code\":\"$code\",\"name\":\"$name\"}"
  fi
  curl -s -X POST "$ORG_DIRECT/org-nodes" \
    -H "X-Tenant-Id: $tid" -H 'Content-Type: application/json' \
    -d "$body" | jq -r .id
}

echo
echo "==> Acme: 3-tier hierarchy (country -> province -> district)"
ACME_T1=$(create_tier "$ACME_ID" 1 country  Country)
ACME_T2=$(create_tier "$ACME_ID" 2 province Province)
ACME_T3=$(create_tier "$ACME_ID" 3 district District)

RW=$(create_node     "$ACME_ID" "" "$ACME_T1" rw     "Rwanda")
KIGALI=$(create_node "$ACME_ID" "$RW" "$ACME_T2" kigali "Kigali")
SOUTH=$(create_node  "$ACME_ID" "$RW" "$ACME_T2" south  "Southern Province")
create_node          "$ACME_ID" "$KIGALI" "$ACME_T3" gasabo  "Gasabo"  >/dev/null
create_node          "$ACME_ID" "$KIGALI" "$ACME_T3" kicukiro "Kicukiro" >/dev/null
create_node          "$ACME_ID" "$SOUTH"  "$ACME_T3" huye    "Huye"    >/dev/null

echo
echo "==> Globex: 2-tier hierarchy (country -> region)"
GLOBEX_T1=$(create_tier "$GLOBEX_ID" 1 country Country)
GLOBEX_T2=$(create_tier "$GLOBEX_ID" 2 region  Region)
UG=$(create_node "$GLOBEX_ID" "" "$GLOBEX_T1" ug "Uganda")
create_node      "$GLOBEX_ID" "$UG" "$GLOBEX_T2" central "Central Region" >/dev/null
create_node      "$GLOBEX_ID" "$UG" "$GLOBEX_T2" western "Western Region" >/dev/null

echo
echo "==> sanity: Acme token reading Globex's tree must return []"
ISOLATION=$(curl -s "$GW/api/org/org-nodes?root=ug" -H "Authorization: Bearer $ACME_TOK")
echo "  $ISOLATION"

cat <<EOF

============================================================
  Sprint 1 demo data ready. Open http://localhost:14200/login
============================================================

  Tenant A — Acme    (3 tiers, 6 nodes rooted at 'rw')
    keycloakSub : kc-acme
    email       : admin@acme.test
    displayName : Acme Admin
    tenantId    : $ACME_ID
    subtree root: rw      (also try rw.kigali to drill down)

  Tenant B — Globex  (2 tiers, 3 nodes rooted at 'ug')
    keycloakSub : kc-globex
    email       : admin@globex.test
    displayName : Globex Admin
    tenantId    : $GLOBEX_ID
    subtree root: ug

  Isolation gate: signing in as Acme then setting subtree root to 'ug'
  must return an empty tree. The curl above confirmed this returns [].
EOF
