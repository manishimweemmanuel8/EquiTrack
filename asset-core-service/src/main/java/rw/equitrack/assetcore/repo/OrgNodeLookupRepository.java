package rw.equitrack.assetcore.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Cross-schema lookup against organization.org_node owned by organization-service.
 * Used as a write-time referential-integrity + cross-tenant guard for asset.org_node_id
 * since no DB-level FK exists across services.
 */
@Repository
public class OrgNodeLookupRepository {

	private final JdbcTemplate jdbc;

	public OrgNodeLookupRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public boolean existsForTenant(UUID orgNodeId, UUID tenantId) {
		Long n = jdbc.queryForObject(
				"SELECT count(*) FROM organization.org_node WHERE id = ? AND tenant_id = ?",
				Long.class, orgNodeId, tenantId);
		return n != null && n > 0;
	}

	/**
	 * Returns asset IDs whose location_point intersects the boundary of the given
	 * org_node, scoped to the same tenant. Uses PostGIS ST_Intersects against
	 * the GiST index on org_node.boundary.
	 */
	public List<UUID> findAssetIdsWithinBoundary(UUID orgNodeId, UUID tenantId) {
		return jdbc.query(
				"SELECT a.id FROM asset_core.asset a " +
				"JOIN organization.org_node n ON n.id = ? " +
				"WHERE a.tenant_id = ? AND n.tenant_id = ? " +
				"  AND n.boundary IS NOT NULL AND a.location_point IS NOT NULL " +
				"  AND ST_Intersects(a.location_point, n.boundary)",
				(rs, rowNum) -> (UUID) rs.getObject(1),
				orgNodeId, tenantId, tenantId);
	}
}
