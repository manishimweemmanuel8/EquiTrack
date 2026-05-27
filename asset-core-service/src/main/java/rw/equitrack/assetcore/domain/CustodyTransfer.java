package rw.equitrack.assetcore.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "custody_transfer", schema = "asset_core")
@EntityListeners(AuditingEntityListener.class)
public class CustodyTransfer {

	@Id
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@Column(name = "tenant_id", nullable = false, updatable = false)
	private UUID tenantId;

	@Column(name = "asset_id", nullable = false, updatable = false)
	private UUID assetId;

	@Column(name = "source_org_node_id", nullable = false, updatable = false)
	private UUID sourceOrgNodeId;

	@Column(name = "target_org_node_id", nullable = false, updatable = false)
	private UUID targetOrgNodeId;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private CustodyTransferStatus status;

	@Column(name = "ack_required", nullable = false)
	private boolean ackRequired;

	@Column(name = "initiated_at", nullable = false)
	private OffsetDateTime initiatedAt;

	@Column(name = "initiated_by")
	private UUID initiatedBy;

	@Column(name = "accepted_at")
	private OffsetDateTime acceptedAt;

	@Column(name = "accepted_by")
	private UUID acceptedBy;

	@Column(name = "expires_at")
	private OffsetDateTime expiresAt;

	@Column(name = "reason")
	private String reason;

	@Column(name = "proof_object_key", length = 512)
	private String proofObjectKey;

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
