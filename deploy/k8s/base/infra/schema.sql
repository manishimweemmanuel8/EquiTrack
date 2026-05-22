-- EquiTrack PostgreSQL schema (placeholder)
-- Full DDL deferred. The schemas below are created so Flyway migrations
-- in auth-service, asset-core-service, and depreciation-engine have
-- isolated namespaces to migrate into.

CREATE SCHEMA IF NOT EXISTS auth;
CREATE SCHEMA IF NOT EXISTS asset_core;
CREATE SCHEMA IF NOT EXISTS depreciation;
