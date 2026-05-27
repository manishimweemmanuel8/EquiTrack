-- Sprint 4: straight-line depreciation runs and their per-asset result lines.
-- Inputs are snapshotted into depreciation_run.inputs_snapshot so re-runs over the
-- same snapshot produce an identical checksum (reproducibility guarantee).

CREATE SCHEMA IF NOT EXISTS depreciation;

CREATE TABLE depreciation.depreciation_run (
    id                UUID PRIMARY KEY,
    tenant_id         UUID         NOT NULL,
    org_node_id       UUID,
    period            DATE         NOT NULL,
    method            VARCHAR(32)  NOT NULL,
    status            VARCHAR(32)  NOT NULL,
    inputs_snapshot   JSONB        NOT NULL DEFAULT '{}'::jsonb,
    checksum          CHAR(64),
    triggered_by      UUID,
    line_count        INTEGER      NOT NULL DEFAULT 0,
    error             TEXT,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    completed_at      TIMESTAMPTZ,
    lock_version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT depreciation_run_method_chk CHECK (method IN ('STRAIGHT_LINE')),
    CONSTRAINT depreciation_run_status_chk CHECK (status IN ('PENDING','COMPLETED','FAILED'))
);

CREATE INDEX depreciation_run_tenant_period_idx
    ON depreciation.depreciation_run (tenant_id, period);

CREATE INDEX depreciation_run_checksum_idx
    ON depreciation.depreciation_run (tenant_id, period, checksum)
    WHERE checksum IS NOT NULL;

CREATE TABLE depreciation.depreciation_line (
    id                         UUID PRIMARY KEY,
    tenant_id                  UUID           NOT NULL,
    run_id                     UUID           NOT NULL REFERENCES depreciation.depreciation_run(id) ON DELETE CASCADE,
    asset_id                   UUID           NOT NULL,
    cost                       NUMERIC(18,2),
    salvage_value              NUMERIC(18,2),
    useful_life_months         INTEGER,
    in_service_date            DATE,
    months_elapsed             INTEGER,
    monthly_depreciation       NUMERIC(18,2),
    period_depreciation        NUMERIC(18,2),
    accumulated_depreciation   NUMERIC(18,2),
    net_book_value             NUMERIC(18,2),
    status                     VARCHAR(32)    NOT NULL,
    skip_reason                TEXT,
    created_at                 TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at                 TIMESTAMPTZ    NOT NULL DEFAULT now(),
    lock_version               BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT depreciation_line_status_chk CHECK (status IN ('OK','SKIPPED_MISSING_INPUT','FULLY_DEPRECIATED'))
);

CREATE INDEX depreciation_line_run_idx ON depreciation.depreciation_line (run_id);
CREATE INDEX depreciation_line_asset_run_idx ON depreciation.depreciation_line (asset_id, run_id);
