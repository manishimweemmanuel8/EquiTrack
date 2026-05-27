-- Sprint 5: two-party custody transfer with threshold-based acknowledgement (product-spec §6.4).

-- Asset template: per-template override flags (sensitivity + monetary override).
ALTER TABLE asset_core.asset_template
    ADD COLUMN requires_transfer_ack       BOOLEAN        NOT NULL DEFAULT FALSE,
    ADD COLUMN transfer_threshold_override NUMERIC(18, 2);

-- Per-tenant default transfer policy (threshold + TTL).
CREATE TABLE asset_core.tenant_transfer_policy (
    tenant_id                   UUID         PRIMARY KEY,
    transfer_threshold_amount   NUMERIC(18, 2),
    transfer_threshold_currency CHAR(3),
    transfer_ttl_days           INTEGER      NOT NULL DEFAULT 14,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version                BIGINT       NOT NULL DEFAULT 0
);

-- Two-party transfer ledger.
CREATE TABLE asset_core.custody_transfer (
    id                     UUID         PRIMARY KEY,
    tenant_id              UUID         NOT NULL,
    asset_id               UUID         NOT NULL REFERENCES asset_core.asset(id) ON DELETE CASCADE,
    source_org_node_id     UUID         NOT NULL,
    target_org_node_id     UUID         NOT NULL,
    status                 VARCHAR(32)  NOT NULL
                            CHECK (status IN ('INITIATED','ACKNOWLEDGED','EXPIRED','AUTO_COMPLETED')),
    ack_required           BOOLEAN      NOT NULL,
    initiated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    initiated_by           UUID,
    accepted_at            TIMESTAMPTZ,
    accepted_by            UUID,
    expires_at             TIMESTAMPTZ,
    reason                 TEXT,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version           BIGINT       NOT NULL DEFAULT 0
);

-- At most one pending (INITIATED) transfer per asset.
CREATE UNIQUE INDEX custody_transfer_one_pending_per_asset
    ON asset_core.custody_transfer (asset_id)
    WHERE status = 'INITIATED';

CREATE INDEX custody_transfer_inbox_idx
    ON asset_core.custody_transfer (tenant_id, target_org_node_id, status);

CREATE INDEX custody_transfer_sweep_idx
    ON asset_core.custody_transfer (status, expires_at)
    WHERE status = 'INITIATED';
