-- Sprint 5: PostGIS support for org_node boundary + centroid.

CREATE EXTENSION IF NOT EXISTS postgis;

ALTER TABLE organization.org_node
    ADD COLUMN boundary geography(MultiPolygon, 4326),
    ADD COLUMN centroid geography(Point, 4326);

CREATE INDEX org_node_boundary_gix
    ON organization.org_node USING GIST (boundary);

CREATE INDEX org_node_centroid_gix
    ON organization.org_node USING GIST (centroid);
