package rw.equitrack.assetcore.events;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AssetLifecycleEvent(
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
