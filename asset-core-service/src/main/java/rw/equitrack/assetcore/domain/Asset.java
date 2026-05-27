package rw.equitrack.assetcore.domain;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "asset", schema = "asset_core")
@AttributeOverride(name = "version", column = @Column(name = "lock_version", nullable = false))
public class Asset extends TenantAwareEntity {

	@Column(name = "org_node_id", nullable = false)
	private UUID orgNodeId;

	@Column(name = "template_id", nullable = false)
	private UUID templateId;

	@Column(name = "template_version", nullable = false)
	private Integer templateVersion;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private JsonNode attributes;

	@Enumerated(EnumType.STRING)
	@Column(name = "lifecycle_status", nullable = false, length = 32)
	private AssetLifecycle lifecycleStatus;

	@OneToMany(mappedBy = "asset", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<AssetPicture> pictures = new ArrayList<>();

	@Column(name = "location_point", columnDefinition = "geography(Point,4326)")
	private Point locationPoint;

	@Column(name = "sync_version", nullable = false)
	private long syncVersion;

	@Column(name = "last_sync_server_seq")
	private Long lastSyncServerSeq;
}
