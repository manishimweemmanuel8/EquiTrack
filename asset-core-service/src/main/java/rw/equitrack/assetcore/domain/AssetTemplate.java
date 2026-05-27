package rw.equitrack.assetcore.domain;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "asset_template", schema = "asset_core")
@AttributeOverride(name = "version", column = @Column(name = "lock_version", nullable = false))
public class AssetTemplate extends TenantAwareEntity {

	@Column(nullable = false, length = 64)
	private String code;

	@Column(name = "version", nullable = false)
	private Integer schemaVersion;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "json_schema", nullable = false, columnDefinition = "jsonb")
	private JsonNode jsonSchema;

	@Column(name = "published_at")
	private OffsetDateTime publishedAt;

	@Column(name = "created_by")
	private UUID createdBy;

	@Column(name = "requires_transfer_ack", nullable = false)
	private boolean requiresTransferAck;

	@Column(name = "transfer_threshold_override")
	private BigDecimal transferThresholdOverride;
}
