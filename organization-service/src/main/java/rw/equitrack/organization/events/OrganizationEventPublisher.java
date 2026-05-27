package rw.equitrack.organization.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Direct Kafka producer for organization.events.v1. Outbox pattern deferred to
 * Sprint 9 per implementation-plan.md. Tolerant of a missing KafkaTemplate so
 * tests without Kafka still load context.
 */
@Component
public class OrganizationEventPublisher {

	private static final Logger log = LoggerFactory.getLogger(OrganizationEventPublisher.class);
	private static final String TOPIC = "organization.events.v1";

	private final KafkaTemplate<String, Object> kafkaTemplate;

	public OrganizationEventPublisher(ObjectProvider<KafkaTemplate<String, Object>> kafkaTemplate) {
		this.kafkaTemplate = kafkaTemplate.getIfAvailable();
	}

	public void tenantCreated(UUID tenantId) {
		publish(tenantId, "TENANT_CREATED", null, null, Map.of());
	}

	public void tenantStatusChanged(UUID tenantId, String status) {
		publish(tenantId, "TENANT_STATUS_CHANGED", null, null, Map.of("status", status));
	}

	public void tierConfigured(UUID tenantId, UUID tierId, String code) {
		publish(tenantId, "TIER_CONFIGURED", null, null,
				Map.of("tier_id", tierId.toString(), "code", code));
	}

	public void nodeCreated(UUID tenantId, UUID nodeId, String path) {
		publish(tenantId, "NODE_CREATED", nodeId, path, Map.of());
	}

	public void nodeMoved(UUID tenantId, UUID nodeId, String oldPath, String newPath) {
		publish(tenantId, "NODE_MOVED", nodeId, newPath,
				Map.of("old_path", oldPath, "new_path", newPath));
	}

	public void nodeArchived(UUID tenantId, UUID nodeId, String path) {
		publish(tenantId, "NODE_ARCHIVED", nodeId, path, Map.of());
	}

	public void nodeDeleted(UUID tenantId, UUID nodeId, String path) {
		publish(tenantId, "NODE_DELETED", nodeId, path, Map.of());
	}

	public void memberAssigned(UUID tenantId, UUID nodeId, UUID userId, UUID roleId) {
		publish(tenantId, "MEMBER_ASSIGNED", nodeId, null,
				Map.of("user_id", userId.toString(),
						"role_id", roleId == null ? "" : roleId.toString()));
	}

	public void memberRemoved(UUID tenantId, UUID nodeId, UUID userId) {
		publish(tenantId, "MEMBER_REMOVED", nodeId, null,
				Map.of("user_id", userId.toString()));
	}

	private void publish(UUID tenantId, String type, UUID nodeId, String path, Map<String, Object> payload) {
		Map<String, Object> event = new HashMap<>();
		event.put("event_id", UUID.randomUUID().toString());
		event.put("tenant_id", tenantId.toString());
		event.put("event_type", type);
		event.put("occurred_at", OffsetDateTime.now().toString());
		event.put("node_id", nodeId == null ? null : nodeId.toString());
		event.put("path", path);
		event.put("payload", payload);

		if (kafkaTemplate == null) {
			log.debug("Kafka not configured; skipping publish of {} for tenant {}", type, tenantId);
			return;
		}
		kafkaTemplate.send(TOPIC, tenantId.toString(), event);
	}
}
