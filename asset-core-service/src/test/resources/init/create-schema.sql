CREATE SCHEMA IF NOT EXISTS asset_core;
CREATE SCHEMA IF NOT EXISTS organization;

-- Minimal organization.org_node so cross-tenant lookups in asset-core tests work
-- without booting the full organization-service migration chain.
CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA public;
CREATE TABLE IF NOT EXISTS organization.org_node (
    id        UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id UUID NOT NULL
);
