-- Sprint 3: expand lifecycle states and add custody table (single-custodian invariant).

ALTER TABLE asset_core.asset
    DROP CONSTRAINT IF EXISTS asset_lifecycle_status_check;

ALTER TABLE asset_core.asset
    ADD CONSTRAINT asset_lifecycle_status_check
    CHECK (lifecycle_status IN ('DRAFT','REGISTERED','IN_SERVICE','DISPOSED','WRITTEN_OFF'));

CREATE TABLE asset_core.custody (
    asset_id              UUID PRIMARY KEY REFERENCES asset_core.asset(id) ON DELETE CASCADE,
    tenant_id             UUID         NOT NULL,
    custodian_org_node_id UUID         NOT NULL,
    assigned_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    assigned_by           UUID,
    reason                TEXT,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version          BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX custody_tenant_custodian_idx
    ON asset_core.custody (tenant_id, custodian_org_node_id);
