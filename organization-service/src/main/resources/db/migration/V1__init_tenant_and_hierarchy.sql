-- Organization service: tenants + variable-depth ltree hierarchy.
-- ADR-012 (ltree), ADR-017 (organization-service), ADR-019 (variable-depth hierarchy).

-- Extensions live in public so types like ltree resolve without schema qualification
-- from any session's default search_path.
CREATE EXTENSION IF NOT EXISTS ltree WITH SCHEMA public;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;

CREATE TABLE organization.tenant (
    id           UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    code         VARCHAR(64)  NOT NULL UNIQUE,
    display_name VARCHAR(255) NOT NULL,
    status       VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version      BIGINT       NOT NULL DEFAULT 0
);

-- Per-tenant tier definitions: ragged trees allowed via allow_skip.
CREATE TABLE organization.org_tier (
    id         UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id  UUID NOT NULL REFERENCES organization.tenant(id) ON DELETE CASCADE,
    depth      SMALLINT NOT NULL CHECK (depth BETWEEN 1 AND 12),
    code       VARCHAR(64)  NOT NULL,
    label      VARCHAR(255) NOT NULL,
    allow_skip BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, depth),
    UNIQUE (tenant_id, code)
);

CREATE TABLE organization.org_node (
    id         UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id  UUID NOT NULL REFERENCES organization.tenant(id) ON DELETE CASCADE,
    parent_id  UUID REFERENCES organization.org_node(id) ON DELETE RESTRICT,
    tier_id    UUID NOT NULL REFERENCES organization.org_tier(id),
    code       VARCHAR(64)  NOT NULL,
    name       VARCHAR(255) NOT NULL,
    path       LTREE        NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version    BIGINT       NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, path)
);

CREATE INDEX org_node_path_gist  ON organization.org_node USING GIST (path);
CREATE INDEX org_node_tenant_idx ON organization.org_node (tenant_id);
CREATE INDEX org_node_parent_idx ON organization.org_node (parent_id);
