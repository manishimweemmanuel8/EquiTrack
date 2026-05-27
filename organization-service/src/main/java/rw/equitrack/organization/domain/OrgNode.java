package rw.equitrack.organization.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnTransformer;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Point;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "org_node", schema = "organization")
public class OrgNode extends TenantAwareEntity {

	@Column(name = "parent_id")
	private UUID parentId;

	@Column(name = "tier_id", nullable = false)
	private UUID tierId;

	@Column(nullable = false, length = 64)
	private String code;

	@Column(nullable = false)
	private String name;

	/**
	 * Stored as ltree; bound as text and cast on read/write so JDBC can carry a String.
	 */
	@Column(nullable = false, columnDefinition = "ltree")
	@ColumnTransformer(read = "path::text", write = "?::ltree")
	private String path;

	@Column(name = "archived_at")
	private Instant archivedAt;

	@Column(name = "boundary", columnDefinition = "geography(MultiPolygon,4326)")
	private MultiPolygon boundary;

	@Column(name = "centroid", columnDefinition = "geography(Point,4326)")
	private Point centroid;
}
