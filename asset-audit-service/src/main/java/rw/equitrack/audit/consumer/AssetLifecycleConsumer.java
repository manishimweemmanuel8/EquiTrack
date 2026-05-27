package rw.equitrack.audit.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import rw.equitrack.audit.domain.AuditEvent;
import rw.equitrack.audit.repo.AuditEventRepository;

@Component
public class AssetLifecycleConsumer {

	private static final Logger log = LoggerFactory.getLogger(AssetLifecycleConsumer.class);

	private final AuditEventRepository repo;

	public AssetLifecycleConsumer(AuditEventRepository repo) {
		this.repo = repo;
	}

	@KafkaListener(topics = "asset.lifecycle.events.v1", groupId = "asset-audit")
	public void onEvent(LifecycleEventPayload payload) {
		if (payload == null || payload.eventId() == null) {
			log.warn("dropping event without eventId");
			return;
		}
		if (repo.existsById(payload.eventId())) {
			return;
		}
		AuditEvent doc = new AuditEvent();
		doc.setId(payload.eventId());
		doc.setEventId(payload.eventId());
		doc.setTenantId(payload.tenantId());
		doc.setAssetId(payload.assetId());
		doc.setType(payload.type());
		doc.setFromStatus(payload.fromStatus());
		doc.setToStatus(payload.toStatus());
		doc.setCustodianOrgNodeId(payload.custodianOrgNodeId());
		doc.setReason(payload.reason());
		doc.setActorId(payload.actorId());
		doc.setOccurredAt(payload.occurredAt());
		try {
			repo.save(doc);
		} catch (DataIntegrityViolationException ignored) {
			// idempotent: another consumer instance won the race
		}
	}
}
