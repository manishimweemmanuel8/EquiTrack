-- Auth service: users, roles, cascading RBAC scopes.
-- ADR-014 (cascading RBAC). Scope roots are ltree paths into organization.org_node;
-- the FK is intentionally omitted because that table lives in another service's schema —
-- referential integrity is enforced at the application layer.

CREATE EXTENSION IF NOT EXISTS ltree WITH SCHEMA public;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;

CREATE TABLE auth.app_user (
    id            UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id     UUID NOT NULL,
    external_sub  VARCHAR(255) NOT NULL,    -- Keycloak subject
    email         VARCHAR(320) NOT NULL,
    display_name  VARCHAR(255) NOT NULL,
    status        VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version       BIGINT       NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, email),
    UNIQUE (external_sub)
);

CREATE TABLE auth.role (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id   UUID NOT NULL,           -- NULL would mean system role; v1 keeps all per-tenant
    code        VARCHAR(64)  NOT NULL,
    label       VARCHAR(255) NOT NULL,
    permissions JSONB        NOT NULL DEFAULT '[]'::jsonb,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (tenant_id, code)
);

CREATE TABLE auth.user_role_scope (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id   UUID NOT NULL,
    user_id     UUID NOT NULL REFERENCES auth.app_user(id) ON DELETE CASCADE,
    role_id     UUID NOT NULL REFERENCES auth.role(id)     ON DELETE RESTRICT,
    scope_root  LTREE NOT NULL,           -- subtree the grant applies to
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, role_id, scope_root)
);

CREATE INDEX user_role_scope_user_idx  ON auth.user_role_scope (user_id);
CREATE INDEX user_role_scope_root_gist ON auth.user_role_scope USING GIST (scope_root);
CREATE INDEX app_user_tenant_idx       ON auth.app_user (tenant_id);
