package rw.equitrack.assetcore.domain;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sync_operation", schema = "asset_core")
@AttributeOverride(name = "version", column = @Column(name = "lock_version", nullable = false))
public class SyncOperation extends TenantAwareEntity {

	public enum OpType { ASSET_CREATE, ASSET_UPDATE }

	public enum Outcome { APPLIED, LWW_WINNER, LWW_LOSER, REJECTED_STALE }

	@Column(name = "server_seq", insertable = false, updatable = false)
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long serverSeq;

	@Column(name = "client_id", nullable = false)
	private UUID clientId;

	@Column(name = "op_id", nullable = false)
	private long opId;

	@Column(name = "idempotency_key", nullable = false, length = 128)
	private String idempotencyKey;

	@Enumerated(EnumType.STRING)
	@Column(name = "op_type", nullable = false, length = 32)
	private OpType opType;

	@Column(name = "asset_id", nullable = false)
	private UUID assetId;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private JsonNode payload;

	@Column(name = "client_timestamp", nullable = false)
	private OffsetDateTime clientTimestamp;

	@Column(name = "server_timestamp", nullable = false)
	private OffsetDateTime serverTimestamp;

	@Enumerated(EnumType.STRING)
	@Column(name = "applied_outcome", nullable = false, length = 32)
	private Outcome appliedOutcome;
}
