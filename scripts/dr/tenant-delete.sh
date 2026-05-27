#!/usr/bin/env bash
# GDPR / "right-to-be-forgotten" delete for a single tenant.
# Removes data from every store; primary store is Postgres which cascades via FKs.
#
# Usage:
#   TENANT_ID=00000000-0000-0000-0000-000000000001 ./tenant-delete.sh
#
# Prereqs (all from Vault / env):
#   PGHOST, PGUSER, PGPASSWORD
#   MONGO_URI
#   MINIO_ENDPOINT, MINIO_AK, MINIO_SK
#   KAFKA_BOOTSTRAP (optional, for purging in-flight offsets)
set -euo pipefail

: "${TENANT_ID:?must set tenant uuid}"

echo "==> [1/4] Postgres: deleting from per-schema tables"
psql -h "$PGHOST" -U "$PGUSER" <<SQL
BEGIN;
DELETE FROM asset_core.asset_pictures   WHERE tenant_id = '$TENANT_ID';
DELETE FROM asset_core.asset_lifecycle  WHERE tenant_id = '$TENANT_ID';
DELETE FROM asset_core.custody          WHERE tenant_id = '$TENANT_ID';
DELETE FROM asset_core.asset            WHERE tenant_id = '$TENANT_ID';
DELETE FROM asset_core.asset_template   WHERE tenant_id = '$TENANT_ID';
DELETE FROM depreciation.depreciation_line WHERE tenant_id = '$TENANT_ID';
DELETE FROM depreciation.depreciation_run  WHERE tenant_id = '$TENANT_ID';
DELETE FROM org.org_node                WHERE tenant_id = '$TENANT_ID';
DELETE FROM org.tenant                  WHERE id        = '$TENANT_ID';
DELETE FROM auth.user_role_scope        WHERE tenant_id = '$TENANT_ID';
DELETE FROM auth.app_user               WHERE tenant_id = '$TENANT_ID';
COMMIT;
SQL

echo "==> [2/4] Mongo: deleting audit events"
mongosh "$MONGO_URI" --quiet --eval "db.audit_events.deleteMany({ tenantId: '$TENANT_ID' });"
mongosh "$MONGO_URI" --quiet --eval "db.depreciation_lines.deleteMany({ tenantId: '$TENANT_ID' });"

echo "==> [3/4] MinIO: removing per-tenant object prefix"
mc alias set hot "$MINIO_ENDPOINT" "$MINIO_AK" "$MINIO_SK"
mc rm --recursive --force "hot/asset-pictures/$TENANT_ID/" || true
mc rm --recursive --force "hot/custody-proofs/$TENANT_ID/" || true

echo "==> [4/4] Logged DSAR completion to compliance trail"
psql -h "$PGHOST" -U "$PGUSER" -c \
  "INSERT INTO compliance.dsar_log(tenant_id, action, completed_at) VALUES ('$TENANT_ID', 'tenant-delete', now());"

echo "==> done"
