#!/usr/bin/env bash
# Restore Postgres from a snapshot to a target host. Designed to be run from
# an admin pod with kubectl exec; expects PGPASSWORD set via Vault.
set -euo pipefail

: "${SNAPSHOT_S3_URI:?must set, e.g. s3://equitrack-backups-prod/pg/pg-2026-05-26-00.sql.gz}"
: "${PGHOST:?target host}"
: "${PGUSER:=postgres}"

WORKDIR=$(mktemp -d)
trap "rm -rf $WORKDIR" EXIT

echo "==> downloading $SNAPSHOT_S3_URI"
aws s3 cp "$SNAPSHOT_S3_URI" "$WORKDIR/snap.sql.gz"

echo "==> restoring to $PGHOST as $PGUSER"
gunzip -c "$WORKDIR/snap.sql.gz" | psql -h "$PGHOST" -U "$PGUSER"

echo "==> done"
