-- EquiTrack PostgreSQL schema (placeholder)
-- Full DDL deferred. The schemas below are created so Flyway migrations
-- in auth-service, asset-core-service, and depreciation-engine have
-- isolated namespaces to migrate into.

CREATE SCHEMA IF NOT EXISTS auth;
CREATE SCHEMA IF NOT EXISTS asset_core;
CREATE SCHEMA IF NOT EXISTS depreciation;
CREATE SCHEMA IF NOT EXISTS organization;

-- ltree is required by organization-service (ADR-012, ADR-019)
-- and by auth-service for cascading RBAC scope_root (ADR-014).
CREATE EXTENSION IF NOT EXISTS ltree;
