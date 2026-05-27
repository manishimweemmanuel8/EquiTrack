-- Sprint 5: PostGIS support for asset geo-location.

CREATE EXTENSION IF NOT EXISTS postgis;

ALTER TABLE asset_core.asset
    ADD COLUMN location_point geography(Point, 4326);

CREATE INDEX asset_location_gix
    ON asset_core.asset USING GIST (location_point);
