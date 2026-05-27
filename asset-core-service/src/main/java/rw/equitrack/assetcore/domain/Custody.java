package rw.equitrack.assetcore.domain;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import jakarta.persistence.EntityListeners;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "custody", schema = "asset_core")
@EntityListeners(AuditingEntityListener.class)
public class Custody {

	@Id
	@Column(name = "asset_id", nullable = false, updatable = false)
	private UUID assetId;

	@Column(name = "tenant_id", nullable = false, updatable = false)
	private UUID tenantId;

	@Column(name = "custodian_org_node_id", nullable = false)
	private UUID custodianOrgNodeId;

	@Column(name = "assigned_at", nullable = false)
	private OffsetDateTime assignedAt;

	@Column(name = "assigned_by")
	private UUID assignedBy;

	@Column(name = "reason")
	private String reason;

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private OffsetDateTime updatedAt;

	@Version
	@Column(name = "lock_version", nullable = false)
	private Long version;
}
