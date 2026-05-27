package rw.equitrack.assetcore.domain;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sync_device", schema = "asset_core")
@AttributeOverride(name = "version", column = @Column(name = "lock_version", nullable = false))
public class SyncDevice extends TenantAwareEntity {

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Column(name = "label", length = 128)
	private String label;

	@Column(name = "last_seen_op_id", nullable = false)
	private long lastSeenOpId;

	@Column(name = "last_seen_at")
	private OffsetDateTime lastSeenAt;

	@Column(name = "registered_at", nullable = false, updatable = false)
	private OffsetDateTime registeredAt;
}
