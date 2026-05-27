-- Pictures attached to an asset; binary payload lives in MinIO via media-service.
-- At least one picture is required per asset (enforced at the service layer).

CREATE TABLE asset_core.asset_picture (
    id           UUID PRIMARY KEY,
    asset_id     UUID         NOT NULL REFERENCES asset_core.asset(id) ON DELETE CASCADE,
    tenant_id    UUID         NOT NULL,
    object_key   TEXT         NOT NULL,
    content_type TEXT,
    size_bytes   BIGINT,
    is_primary   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX asset_picture_asset_idx ON asset_core.asset_picture (asset_id);
CREATE UNIQUE INDEX asset_picture_primary_uq
    ON asset_core.asset_picture (asset_id) WHERE is_primary;
