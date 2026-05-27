package rw.equitrack.audit.consumer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.OffsetDateTime;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LifecycleEventPayload(
		String eventId,
		OffsetDateTime occurredAt,
		UUID tenantId,
		UUID assetId,
		String type,
		String fromStatus,
		String toStatus,
		UUID custodianOrgNodeId,
		String reason,
		UUID actorId) {
}
