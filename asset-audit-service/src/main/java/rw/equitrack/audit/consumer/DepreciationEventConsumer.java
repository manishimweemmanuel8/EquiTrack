package rw.equitrack.audit.consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import rw.equitrack.audit.domain.DepreciationLineDoc;
import rw.equitrack.audit.repo.DepreciationLineRepository;

import java.time.OffsetDateTime;

@Component
public class DepreciationEventConsumer {

	private static final Logger log = LoggerFactory.getLogger(DepreciationEventConsumer.class);

	private final DepreciationLineRepository repo;

	public DepreciationEventConsumer(DepreciationLineRepository repo) {
		this.repo = repo;
	}

	@KafkaListener(topics = "depreciation.run.completed.v1", groupId = "asset-audit-depreciation",
			containerFactory = "depreciationListenerContainerFactory")
	public void onEvent(DepreciationRunEventPayload payload) {
		if (payload == null || payload.runId() == null || payload.lines() == null) {
			log.warn("dropping depreciation event without runId or lines");
			return;
		}
		OffsetDateTime now = OffsetDateTime.now();
		for (DepreciationRunEventPayload.Line line : payload.lines()) {
			DepreciationLineDoc doc = new DepreciationLineDoc();
			doc.setId(payload.runId() + ":" + line.assetId());
			doc.setTenantId(payload.tenantId());
			doc.setRunId(payload.runId());
			doc.setOrgNodeId(payload.orgNodeId());
			doc.setAssetId(line.assetId());
			doc.setPeriod(payload.period());
			doc.setMethod(line.method() != null ? line.method() : payload.method());
			doc.setStatus(line.status());
			doc.setCost(line.cost());
			doc.setSalvageValue(line.salvageValue());
			doc.setPeriodDepreciation(line.periodDepreciation());
			doc.setAccumulatedDepreciation(line.accumulatedDepreciation());
			doc.setNetBookValue(line.netBookValue());
			doc.setChecksum(payload.checksum());
			doc.setReceivedAt(now);
			try {
				repo.save(doc);
			} catch (DuplicateKeyException ignored) {
				// idempotent: a prior consumer instance already stored this line
			}
		}
	}
}
