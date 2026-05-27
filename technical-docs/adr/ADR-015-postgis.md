# Architectural Decision Record (ADR)-015 — PostgreSQL Geographic Information System extension (PostGIS) for Asset and Admin-Boundary Geospatial Queries

| Field    | Value     |
| -------- | --------- |
| Status   | Accepted  |
| Date     | 2026-05-22 |
| Related  | [hierarchy-and-multitenancy.md §6](../architecture/multitenancy.md) |

## Context

Assets in the EquiTrack target market are bound to physical places: a tractor on a parcel, a tower at coordinates, a brewing vat at a plant. Public-sector users need "all assets within Sector X's polygon" queries; field officers need "nearest assets to my location" queries. Administrative polygons (Province / District / Sector / Cell / Village) must be stored as boundary geometries for map rendering and containment checks.

## Decision

Enable the **PostGIS** extension on `asset-core-db` and `organization-db`:

- `org_node.boundary GEOGRAPHY(MultiPolygon,4326)` + `centroid GEOGRAPHY(Point,4326)`.
- `asset.location GEOGRAPHY(Point,4326)`.
- Generalized Search Tree (GiST) indexes on all three columns.
- Standard Spatial Reference System Identifier (SRID) 4326 (World Geodetic System 1984 — WGS-84) end-to-end; transform on display only.

Containment, intersection, and distance queries run as native Structured Query Language (SQL) alongside ordinary asset queries — no separate geo service, no cross-Database (DB) joins.

## Alternatives Considered

- **Dedicated geo service (e.g., GeoServer, PostGIS-Foreign Data Wrapper (FDW) from a separate cluster)** — extra operator and network hop for zero functional benefit at this scale.
- **Lat/lng as plain columns + Haversine in app code** — works for distance only, not for polygon containment; loses GiST acceleration.
- **MongoDB geo indexes** — viable but assets and admin boundaries already live in Postgres; splitting them is unnecessary.

## Consequences

- **Positive.** One engine, one operator (CloudNativePG), one query language. Co-located with the hierarchy tables (ADR-012) so subtree + spatial queries combine naturally.
- **Negative.** PostGIS extension must be enabled in the Postgres operator image — handled at cluster provisioning, not per-deploy.
- **Data import.** National gazetteer / Keyhole Markup Language (KML) imports for Rwanda's admin boundaries are a one-time loader job; documented in the implementation plan.
