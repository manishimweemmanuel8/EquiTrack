package rw.equitrack.assetcore.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.assetcore.domain.Asset;
import rw.equitrack.assetcore.domain.AssetLifecycle;
import rw.equitrack.assetcore.domain.AssetTemplate;
import rw.equitrack.assetcore.domain.Custody;
import rw.equitrack.assetcore.domain.CustodyTransfer;
import rw.equitrack.assetcore.domain.CustodyTransferStatus;
import rw.equitrack.assetcore.domain.TenantTransferPolicy;
import rw.equitrack.assetcore.events.AssetLifecycleEvent;
import rw.equitrack.assetcore.events.AssetLifecyclePublisher;
import rw.equitrack.assetcore.media.MediaClient;
import rw.equitrack.assetcore.repo.AssetRepository;
import rw.equitrack.assetcore.repo.AssetTemplateRepository;
import rw.equitrack.assetcore.repo.CustodyRepository;
import rw.equitrack.assetcore.repo.CustodyTransferRepository;
import rw.equitrack.assetcore.repo.OrgNodeLookupRepository;
import rw.equitrack.assetcore.repo.TenantTransferPolicyRepository;
import rw.equitrack.shared.tenant.TenantContext;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class CustodyService {

	static final int DEFAULT_TTL_DAYS = 14;

	private final CustodyRepository custodies;
	private final CustodyTransferRepository transfers;
	private final AssetRepository assets;
	private final AssetTemplateRepository templates;
	private final OrgNodeLookupRepository orgNodes;
	private final TenantTransferPolicyRepository policies;
	private final AssetLifecyclePublisher publisher;
	private final MediaClient media;

	public CustodyService(CustodyRepository custodies,
	                      CustodyTransferRepository transfers,
	                      AssetRepository assets,
	                      AssetTemplateRepository templates,
	                      OrgNodeLookupRepository orgNodes,
	                      TenantTransferPolicyRepository policies,
	                      AssetLifecyclePublisher publisher,
	                      MediaClient media) {
		this.custodies = custodies;
		this.transfers = transfers;
		this.assets = assets;
		this.templates = templates;
		this.orgNodes = orgNodes;
		this.policies = policies;
		this.publisher = publisher;
		this.media = media;
	}

	@Transactional(readOnly = true)
	public Optional<Custody> get(UUID assetId) {
		return custodies.findById(assetId);
	}

	@Transactional(readOnly = true)
	public List<CustodyTransfer> inbox(List<UUID> targetOrgNodeIds) {
		if (targetOrgNodeIds == null || targetOrgNodeIds.isEmpty()) {
			return transfers.findAllByStatus(CustodyTransferStatus.INITIATED);
		}
		return transfers.findAllByTargetOrgNodeIdInAndStatus(targetOrgNodeIds, CustodyTransferStatus.INITIATED);
	}

	/**
	 * Initiate a transfer. If asset value is below threshold and the template
	 * does not flag sensitivity, the transfer auto-completes; otherwise it
	 * waits for target acknowledgement.
	 */
	@Transactional
	public CustodyTransfer initiate(UUID assetId, UUID targetOrgNodeId, String reason, UUID actorId) {
		UUID tenantId = TenantContext.get();
		Asset asset = assets.findById(assetId).orElseThrow(() -> new AssetNotFoundException(assetId));
		AssetLifecycle status = asset.getLifecycleStatus();
		if (status != AssetLifecycle.REGISTERED && status != AssetLifecycle.IN_SERVICE) {
			throw new CustodyNotTransferableException(status);
		}
		if (!orgNodes.existsForTenant(targetOrgNodeId, tenantId)) {
			throw new OrgNodeNotFoundException(targetOrgNodeId);
		}
		if (transfers.findFirstByAssetIdAndStatus(assetId, CustodyTransferStatus.INITIATED).isPresent()) {
			throw new TransferNotAcceptableException("A pending transfer already exists for asset " + assetId);
		}

		Custody current = custodies.findById(assetId).orElseThrow(
				() -> new TransferNotAcceptableException("Asset " + assetId + " has no current custody"));
		UUID sourceOrgNodeId = current.getCustodianOrgNodeId();

		AssetTemplate template = templates.findById(asset.getTemplateId()).orElse(null);
		boolean ackRequired = requiresAcknowledgement(tenantId, asset, template);
		int ttlDays = resolveTtlDays(tenantId);

		CustodyTransfer t = new CustodyTransfer();
		t.setId(UUID.randomUUID());
		t.setTenantId(tenantId);
		t.setAssetId(assetId);
		t.setSourceOrgNodeId(sourceOrgNodeId);
		t.setTargetOrgNodeId(targetOrgNodeId);
		t.setAckRequired(ackRequired);
		t.setInitiatedAt(OffsetDateTime.now());
		t.setInitiatedBy(actorId);
		t.setReason(reason);
		t.setExpiresAt(OffsetDateTime.now().plusDays(ttlDays));

		if (!ackRequired) {
			t.setStatus(CustodyTransferStatus.AUTO_COMPLETED);
			t.setAcceptedAt(OffsetDateTime.now());
			t.setAcceptedBy(actorId);
			CustodyTransfer saved = transfers.save(t);
			applyCustodyChange(current, targetOrgNodeId, reason, actorId);
			publish(asset, t, "AssetTransferred");
			return saved;
		}

		t.setStatus(CustodyTransferStatus.INITIATED);
		CustodyTransfer saved = transfers.save(t);
		publish(asset, t, "AssetTransferInitiated");
		return saved;
	}

	/**
	 * Target custodian acknowledges a pending transfer.
	 */
	@Transactional
	public CustodyTransfer accept(UUID transferId, UUID actorId, String proofObjectKey) {
		UUID tenantId = TenantContext.get();
		if (proofObjectKey == null || proofObjectKey.isBlank()) {
			throw new TransferNotAcceptableException("proofObjectKey is required");
		}
		if (!media.exists(MediaClient.CUSTODY_PROOFS, proofObjectKey)) {
			throw new TransferNotAcceptableException("proofObjectKey not found in custody-proofs bucket");
		}
		CustodyTransfer t = transfers.findById(transferId)
				.orElseThrow(() -> new TransferNotFoundException(transferId));
		if (!t.getTenantId().equals(tenantId)) {
			throw new TransferNotFoundException(transferId);
		}
		if (t.getStatus() != CustodyTransferStatus.INITIATED) {
			throw new TransferNotAcceptableException("Transfer is " + t.getStatus());
		}
		if (t.getExpiresAt() != null && t.getExpiresAt().isBefore(OffsetDateTime.now())) {
			throw new TransferNotAcceptableException("Transfer has expired");
		}

		Asset asset = assets.findById(t.getAssetId())
				.orElseThrow(() -> new AssetNotFoundException(t.getAssetId()));
		Custody current = custodies.findById(t.getAssetId())
				.orElseThrow(() -> new TransferNotAcceptableException("Custody missing"));

		t.setStatus(CustodyTransferStatus.ACKNOWLEDGED);
		t.setAcceptedAt(OffsetDateTime.now());
		t.setAcceptedBy(actorId);
		t.setProofObjectKey(proofObjectKey);
		CustodyTransfer saved = transfers.save(t);
		applyCustodyChange(current, t.getTargetOrgNodeId(), t.getReason(), actorId);
		publish(asset, t, "AssetTransferred");
		return saved;
	}

	/**
	 * Legacy single-step transfer (Sprint 3 behaviour). Kept for compatibility
	 * with existing endpoint; new code should use {@link #initiate(UUID, UUID, String, UUID)}.
	 */
	@Transactional
	public Custody transfer(UUID assetId, UUID newCustodianOrgNodeId, String reason, UUID actorId) {
		initiate(assetId, newCustodianOrgNodeId, reason, actorId);
		return custodies.findById(assetId).orElseThrow();
	}

	/**
	 * Sweep stale INITIATED transfers and mark them EXPIRED. Runs every
	 * {@code equitrack.transfer.sweep-interval} (default 5 minutes). Multiple
	 * replicas may race; the outcome is idempotent (status check inside the tx).
	 */
	@Scheduled(fixedDelayString = "${equitrack.transfer.sweep-interval-ms:300000}")
	@Transactional
	public void expireStale() {
		List<CustodyTransfer> stale = transfers.findExpired(CustodyTransferStatus.INITIATED, OffsetDateTime.now());
		for (CustodyTransfer t : stale) {
			if (t.getStatus() != CustodyTransferStatus.INITIATED) {
				continue;
			}
			t.setStatus(CustodyTransferStatus.EXPIRED);
			transfers.save(t);
			Asset asset = assets.findById(t.getAssetId()).orElse(null);
			if (asset != null) {
				publish(asset, t, "AssetTransferCancelled");
			}
		}
	}

	private void applyCustodyChange(Custody custody, UUID newOrgNodeId, String reason, UUID actorId) {
		custody.setCustodianOrgNodeId(newOrgNodeId);
		custody.setAssignedAt(OffsetDateTime.now());
		custody.setAssignedBy(actorId);
		custody.setReason(reason);
		custodies.save(custody);
	}

	private boolean requiresAcknowledgement(UUID tenantId, Asset asset, AssetTemplate template) {
		if (template != null && template.isRequiresTransferAck()) {
			return true;
		}
		BigDecimal threshold = resolveThreshold(tenantId, template);
		if (threshold == null) {
			return false;
		}
		BigDecimal value = readAcquisitionCost(asset.getAttributes());
		return value != null && value.compareTo(threshold) >= 0;
	}

	private BigDecimal resolveThreshold(UUID tenantId, AssetTemplate template) {
		if (template != null && template.getTransferThresholdOverride() != null) {
			return template.getTransferThresholdOverride();
		}
		return policies.findById(tenantId).map(TenantTransferPolicy::getThresholdAmount).orElse(null);
	}

	private int resolveTtlDays(UUID tenantId) {
		return policies.findById(tenantId)
				.map(TenantTransferPolicy::getTtlDays)
				.orElse(DEFAULT_TTL_DAYS);
	}

	private BigDecimal readAcquisitionCost(JsonNode attributes) {
		if (attributes == null) {
			return null;
		}
		JsonNode node = attributes.get("acquisitionCost");
		if (node == null || node.isNull()) {
			return null;
		}
		if (node.isNumber()) {
			return node.decimalValue();
		}
		try {
			return new BigDecimal(node.asText());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private void publish(Asset asset, CustodyTransfer t, String type) {
		AssetLifecycleEvent event = new AssetLifecycleEvent(
				UUID.randomUUID().toString(),
				OffsetDateTime.now(),
				asset.getTenantId(),
				asset.getId(),
				type,
				asset.getLifecycleStatus().name(),
				asset.getLifecycleStatus().name(),
				t.getTargetOrgNodeId(),
				t.getReason(),
				t.getAcceptedBy() != null ? t.getAcceptedBy() : t.getInitiatedBy());
		publisher.publish(event);
	}
}
