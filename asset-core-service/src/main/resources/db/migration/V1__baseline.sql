-- Baseline migration so Flyway has a starting point.
-- Domain tables (asset_template, asset, custody) land in V2 during Sprint 2.

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS ltree;
