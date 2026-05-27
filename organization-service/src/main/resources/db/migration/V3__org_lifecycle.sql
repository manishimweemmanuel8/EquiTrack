-- Org structure completion: soft-delete on nodes, tier kind classifier,
-- node membership table.

ALTER TABLE organization.org_tier
    ADD COLUMN kind VARCHAR(32) NOT NULL DEFAULT 'GENERIC'
        CHECK (kind IN ('GENERIC', 'DEPARTMENT', 'LOCATION', 'BRANCH'));

ALTER TABLE organization.org_node
    ADD COLUMN archived_at TIMESTAMPTZ NULL;

CREATE INDEX org_node_active_idx
    ON organization.org_node (tenant_id) WHERE archived_at IS NULL;

CREATE TABLE organization.org_node_member (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id   UUID NOT NULL REFERENCES organization.tenant(id) ON DELETE CASCADE,
    node_id     UUID NOT NULL REFERENCES organization.org_node(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL,                 -- FK omitted (cross-service)
    role_id     UUID NULL,                     -- optional auth.role link
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    assigned_by UUID NULL,
    UNIQUE (node_id, user_id)
);

CREATE INDEX org_node_member_node_idx   ON organization.org_node_member (node_id);
CREATE INDEX org_node_member_tenant_idx ON organization.org_node_member (tenant_id);
CREATE INDEX org_node_member_user_idx   ON organization.org_node_member (user_id);
