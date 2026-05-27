package rw.equitrack.depreciation.domain;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "depreciation_run", schema = "depreciation")
@AttributeOverride(name = "version", column = @Column(name = "lock_version", nullable = false))
public class DepreciationRun extends TenantAwareEntity {

	@Column(name = "org_node_id")
	private UUID orgNodeId;

	@Column(nullable = false)
	private LocalDate period;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private DepreciationMethod method;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private RunStatus status;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(name = "inputs_snapshot", nullable = false, columnDefinition = "jsonb")
	private JsonNode inputsSnapshot;

	@Column(length = 64)
	private String checksum;

	@Column(name = "triggered_by")
	private UUID triggeredBy;

	@Column(name = "line_count", nullable = false)
	private int lineCount;

	@Column
	private String error;

	@Column(name = "completed_at")
	private OffsetDateTime completedAt;
}
