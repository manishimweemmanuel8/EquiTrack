-- Sprint 2: asset_template (versioned JSON Schema per ADR-013) + asset (JSONB attributes).

CREATE TABLE asset_core.asset_template (
    id            UUID PRIMARY KEY,
    tenant_id     UUID         NOT NULL,
    code          VARCHAR(64)  NOT NULL,
    version       INTEGER      NOT NULL,
    json_schema   JSONB        NOT NULL,
    published_at  TIMESTAMPTZ,
    created_by    UUID,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version  BIGINT       NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, code, version)
);

CREATE INDEX asset_template_tenant_code_idx
    ON asset_core.asset_template (tenant_id, code);

CREATE TABLE asset_core.asset (
    id                UUID PRIMARY KEY,
    tenant_id         UUID         NOT NULL,
    org_node_id       UUID         NOT NULL,
    template_id       UUID         NOT NULL REFERENCES asset_core.asset_template(id),
    template_version  INTEGER      NOT NULL,
    attributes        JSONB        NOT NULL DEFAULT '{}'::jsonb,
    lifecycle_status  VARCHAR(32)  NOT NULL CHECK (lifecycle_status IN ('DRAFT','REGISTERED')),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    lock_version      BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX asset_tenant_node_idx ON asset_core.asset (tenant_id, org_node_id);
CREATE INDEX asset_attributes_gin  ON asset_core.asset USING GIN (attributes jsonb_path_ops);
