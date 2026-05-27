package rw.equitrack.assetcore.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Direct Kafka producer for asset.lifecycle.events.v1. Transactional outbox is
 * deferred to Sprint 9; this publisher writes in-band with the DB transaction
 * and accepts at-least-once delivery with possible loss on broker outage.
 * Tolerant of a missing KafkaTemplate so tests without Kafka still load context.
 */
@Component
public class AssetLifecyclePublisher {

	public static final String TOPIC = "asset.lifecycle.events.v1";

	private static final Logger log = LoggerFactory.getLogger(AssetLifecyclePublisher.class);

	private final KafkaTemplate<String, Object> kafkaTemplate;

	public AssetLifecyclePublisher(ObjectProvider<KafkaTemplate<String, Object>> kafkaTemplate) {
		this.kafkaTemplate = kafkaTemplate.getIfAvailable();
	}

	public void publish(AssetLifecycleEvent event) {
		if (kafkaTemplate == null) {
			log.debug("Kafka not configured; skipping publish of {} for asset {}", event.type(), event.assetId());
			return;
		}
		kafkaTemplate.send(TOPIC, event.assetId().toString(), event);
	}
}
