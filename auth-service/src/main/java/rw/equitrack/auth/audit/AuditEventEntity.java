package rw.equitrack.auth.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "audit_event", schema = "auth")
public class AuditEventEntity {

	@Id
	@Column(nullable = false)
	private UUID id;

	@Column(name = "tenant_id")
	private UUID tenantId;

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(nullable = false, length = 128)
	private String action;

	@Column(name = "target_type", length = 64)
	private String targetType;

	@Column(name = "target_id", length = 128)
	private String targetId;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private Map<String, Object> payload = Map.of();

	@Column(length = 64)
	private String ip;

	@Column(name = "occurred_at", nullable = false)
	private OffsetDateTime occurredAt;
}
