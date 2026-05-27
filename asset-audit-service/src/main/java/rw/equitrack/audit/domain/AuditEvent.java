package rw.equitrack.audit.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.OffsetDateTime;
import java.util.UUID;

@Document(collection = "audit_events")
@CompoundIndex(name = "tenant_asset_time_idx", def = "{'tenantId': 1, 'assetId': 1, 'occurredAt': -1}")
public class AuditEvent {

	@Id
	private String id;

	@Indexed(unique = true)
	private String eventId;

	private UUID tenantId;
	private UUID assetId;
	private String type;
	private String fromStatus;
	private String toStatus;
	private UUID custodianOrgNodeId;
	private String reason;
	private UUID actorId;
	private OffsetDateTime occurredAt;

	public AuditEvent() {}

	public String getId() { return id; }
	public void setId(String id) { this.id = id; }
	public String getEventId() { return eventId; }
	public void setEventId(String eventId) { this.eventId = eventId; }
	public UUID getTenantId() { return tenantId; }
	public void setTenantId(UUID tenantId) { this.tenantId = tenantId; }
	public UUID getAssetId() { return assetId; }
	public void setAssetId(UUID assetId) { this.assetId = assetId; }
	public String getType() { return type; }
	public void setType(String type) { this.type = type; }
	public String getFromStatus() { return fromStatus; }
	public void setFromStatus(String fromStatus) { this.fromStatus = fromStatus; }
	public String getToStatus() { return toStatus; }
	public void setToStatus(String toStatus) { this.toStatus = toStatus; }
	public UUID getCustodianOrgNodeId() { return custodianOrgNodeId; }
	public void setCustodianOrgNodeId(UUID id) { this.custodianOrgNodeId = id; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public UUID getActorId() { return actorId; }
	public void setActorId(UUID actorId) { this.actorId = actorId; }
	public OffsetDateTime getOccurredAt() { return occurredAt; }
	public void setOccurredAt(OffsetDateTime t) { this.occurredAt = t; }
}
