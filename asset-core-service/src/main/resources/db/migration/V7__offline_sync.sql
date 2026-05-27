-- Sprint 6: offline sync per ADR-016. Per-device Lamport op_id + LWW conflict resolution.

CREATE TABLE asset_core.sync_device (
    id                UUID PRIMARY KEY,
    tenant_id         UUID         NOT NULL,
    user_id           UUID         NOT NULL,
    label             VARCHAR(128),
    last_seen_op_id   BIGINT       NOT NULL DEFAULT 0,
    last_seen_at      TIMESTAMPTZ,
    registered_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version      BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX sync_device_tenant_user_idx
    ON asset_core.sync_device (tenant_id, user_id);

CREATE TABLE asset_core.sync_operation (
    id                  UUID PRIMARY KEY,
    server_seq          BIGSERIAL    NOT NULL UNIQUE,
    tenant_id           UUID         NOT NULL,
    client_id           UUID         NOT NULL REFERENCES asset_core.sync_device(id),
    op_id               BIGINT       NOT NULL,
    idempotency_key     VARCHAR(128) NOT NULL,
    op_type             VARCHAR(32)  NOT NULL CHECK (op_type IN ('ASSET_CREATE','ASSET_UPDATE')),
    asset_id            UUID         NOT NULL,
    payload             JSONB        NOT NULL,
    client_timestamp    TIMESTAMPTZ  NOT NULL,
    server_timestamp    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    applied_outcome     VARCHAR(32)  NOT NULL CHECK (applied_outcome IN ('APPLIED','LWW_WINNER','LWW_LOSER','REJECTED_STALE')),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version        BIGINT       NOT NULL DEFAULT 0,
    UNIQUE (client_id, op_id),
    UNIQUE (tenant_id, idempotency_key)
);

CREATE INDEX sync_operation_tenant_seq_idx
    ON asset_core.sync_operation (tenant_id, server_seq);

CREATE INDEX sync_operation_asset_idx
    ON asset_core.sync_operation (asset_id);

ALTER TABLE asset_core.asset
    ADD COLUMN sync_version           BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN last_sync_server_seq   BIGINT;
