package rw.equitrack.auth.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class AuthEventPublisher {

	private static final Logger log = LoggerFactory.getLogger(AuthEventPublisher.class);
	private static final String TOPIC = "auth.user.events.v1";

	private final KafkaTemplate<String, Object> kafka;

	public AuthEventPublisher(ObjectProvider<KafkaTemplate<String, Object>> kafka) {
		this.kafka = kafka.getIfAvailable();
	}

	public void userProvisioned(UUID tenantId, UUID userId, String email) {
		publish(tenantId, "USER_PROVISIONED", userId,
				Map.of("email", email));
	}

	public void grantChanged(UUID tenantId, UUID userId, UUID roleId, String scopeRoot) {
		publish(tenantId, "GRANT_CHANGED", userId,
				Map.of("role_id", roleId.toString(), "scope_root", scopeRoot));
	}

	private void publish(UUID tenantId, String type, UUID userId, Map<String, Object> payload) {
		Map<String, Object> event = new HashMap<>();
		event.put("event_id", UUID.randomUUID().toString());
		event.put("tenant_id", tenantId.toString());
		event.put("event_type", type);
		event.put("occurred_at", OffsetDateTime.now().toString());
		event.put("user_id", userId.toString());
		event.put("payload", payload);
		if (kafka == null) {
			log.debug("Kafka not configured; skipping {} for tenant {}", type, tenantId);
			return;
		}
		kafka.send(TOPIC, tenantId.toString(), event);
	}
}
