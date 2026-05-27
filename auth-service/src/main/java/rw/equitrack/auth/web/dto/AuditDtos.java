package rw.equitrack.auth.web.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AuditDtos {

	public record AuditEventResponse(
			UUID id,
			UUID tenantId,
			UUID actorUserId,
			String action,
			String targetType,
			String targetId,
			Map<String, Object> payload,
			String ip,
			OffsetDateTime occurredAt) { }

	public record AuditPageResponse(
			List<AuditEventResponse> items,
			int page,
			int size,
			long totalItems,
			int totalPages) { }

	private AuditDtos() { }
}
