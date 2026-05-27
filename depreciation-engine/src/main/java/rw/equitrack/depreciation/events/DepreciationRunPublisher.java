package rw.equitrack.depreciation.events;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.domain.DepreciationLine;
import rw.equitrack.depreciation.domain.DepreciationRun;

import java.util.ArrayList;
import java.util.List;

/**
 * Publishes {@code depreciation.run.completed.v1} when a run finishes.
 * Tolerant of a missing KafkaTemplate so unit tests without Kafka still load
 * the application context.
 */
@Component
public class DepreciationRunPublisher {

	public static final String TOPIC = "depreciation.run.completed.v1";

	private static final Logger log = LoggerFactory.getLogger(DepreciationRunPublisher.class);

	private final KafkaTemplate<String, Object> kafkaTemplate;

	public DepreciationRunPublisher(ObjectProvider<KafkaTemplate<String, Object>> kafkaTemplate) {
		this.kafkaTemplate = kafkaTemplate.getIfAvailable();
	}

	public void publish(DepreciationRun run, List<DepreciationLine> lines) {
		if (kafkaTemplate == null) {
			log.debug("Kafka not configured; skipping publish of run {}", run.getId());
			return;
		}
		List<DepreciationRunCompletedEvent.Line> payloadLines = new ArrayList<>(lines.size());
		for (DepreciationLine l : lines) {
			payloadLines.add(new DepreciationRunCompletedEvent.Line(
					l.getAssetId(),
					l.getMethod() == null ? null : l.getMethod().name(),
					l.getStatus() == null ? null : l.getStatus().name(),
					l.getCost(),
					l.getSalvageValue(),
					l.getPeriodDepreciation(),
					l.getAccumulatedDepreciation(),
					l.getNetBookValue()));
		}
		DepreciationRunCompletedEvent event = new DepreciationRunCompletedEvent(
				run.getId(),
				run.getTenantId(),
				run.getOrgNodeId(),
				run.getPeriod(),
				run.getMethod() == null ? null : run.getMethod().name(),
				run.getChecksum(),
				payloadLines);
		kafkaTemplate.send(TOPIC, run.getId().toString(), event);
	}
}
