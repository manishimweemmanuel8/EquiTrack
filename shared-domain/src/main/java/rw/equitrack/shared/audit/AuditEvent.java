package rw.equitrack.shared.audit;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public record AuditEvent(
		UUID id,
		UUID tenantId,
		UUID actorUserId,
		String action,
		String targetType,
		String targetId,
		Map<String, Object> payload,
		String ip,
		OffsetDateTime occurredAt) {

	public static Builder builder() {
		return new Builder();
	}

	public static final class Builder {
		private UUID id;
		private UUID tenantId;
		private UUID actorUserId;
		private String action;
		private String targetType;
		private String targetId;
		private Map<String, Object> payload = Map.of();
		private String ip;
		private OffsetDateTime occurredAt;

		public Builder id(UUID v) { this.id = v; return this; }
		public Builder tenantId(UUID v) { this.tenantId = v; return this; }
		public Builder actorUserId(UUID v) { this.actorUserId = v; return this; }
		public Builder action(String v) { this.action = v; return this; }
		public Builder targetType(String v) { this.targetType = v; return this; }
		public Builder targetId(String v) { this.targetId = v; return this; }
		public Builder payload(Map<String, Object> v) { this.payload = v == null ? Map.of() : v; return this; }
		public Builder ip(String v) { this.ip = v; return this; }
		public Builder occurredAt(OffsetDateTime v) { this.occurredAt = v; return this; }

		public AuditEvent build() {
			return new AuditEvent(
					id == null ? UUID.randomUUID() : id,
					tenantId,
					actorUserId,
					action,
					targetType,
					targetId,
					payload,
					ip,
					occurredAt == null ? OffsetDateTime.now() : occurredAt);
		}
	}
}
