package rw.equitrack.assetcore.sync;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.assetcore.domain.Asset;
import rw.equitrack.assetcore.domain.AssetLifecycle;
import rw.equitrack.assetcore.domain.SyncDevice;
import rw.equitrack.assetcore.domain.SyncOperation;
import rw.equitrack.assetcore.events.AssetLifecycleEvent;
import rw.equitrack.assetcore.events.AssetLifecyclePublisher;
import rw.equitrack.assetcore.repo.AssetRepository;
import rw.equitrack.assetcore.repo.SyncDeviceRepository;
import rw.equitrack.assetcore.repo.SyncOperationRepository;
import rw.equitrack.assetcore.sync.SyncDtos.RegisterDeviceRequest;
import rw.equitrack.assetcore.sync.SyncDtos.RegisterDeviceResponse;
import rw.equitrack.assetcore.sync.SyncDtos.SyncDelta;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPullResponse;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPushOperation;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPushRequest;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPushResponse;
import rw.equitrack.assetcore.sync.SyncDtos.SyncPushResult;
import rw.equitrack.shared.tenant.TenantContext;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class SyncService {

	private static final int MAX_PULL_BATCH = 500;

	private final SyncDeviceRepository devices;
	private final SyncOperationRepository operations;
	private final AssetRepository assets;
	private final AssetLifecyclePublisher publisher;

	public SyncService(SyncDeviceRepository devices,
	                   SyncOperationRepository operations,
	                   AssetRepository assets,
	                   AssetLifecyclePublisher publisher) {
		this.devices = devices;
		this.operations = operations;
		this.assets = assets;
		this.publisher = publisher;
	}

	@Transactional
	public RegisterDeviceResponse registerDevice(RegisterDeviceRequest req, UUID userId) {
		SyncDevice d = new SyncDevice();
		d.setTenantId(TenantContext.get());
		d.setUserId(userId);
		d.setLabel(req == null ? null : req.label());
		d.setLastSeenOpId(0L);
		d.setRegisteredAt(OffsetDateTime.now());
		d.setLastSeenAt(OffsetDateTime.now());
		SyncDevice saved = devices.save(d);
		return new RegisterDeviceResponse(saved.getId(), 0L);
	}

	@Transactional
	public SyncPushResponse push(SyncPushRequest req, UUID actorId) {
		UUID tenantId = TenantContext.get();
		SyncDevice device = devices.findById(req.clientId())
				.orElseThrow(() -> new DeviceNotRegisteredException(req.clientId()));
		if (!device.getTenantId().equals(tenantId)) {
			throw new DeviceNotRegisteredException(req.clientId());
		}
		List<SyncPushResult> results = new ArrayList<>(req.operations().size());
		for (SyncPushOperation op : req.operations()) {
			results.add(applyOne(device, op, tenantId, actorId));
		}
		device.setLastSeenAt(OffsetDateTime.now());
		devices.save(device);
		return new SyncPushResponse(results);
	}

	private SyncPushResult applyOne(SyncDevice device, SyncPushOperation op, UUID tenantId, UUID actorId) {
		Optional<SyncOperation> replay = operations.findByIdempotencyKey(op.idempotencyKey());
		if (replay.isPresent()) {
			SyncOperation prior = replay.get();
			return new SyncPushResult(prior.getOpId(), prior.getIdempotencyKey(),
					prior.getAssetId(), prior.getAppliedOutcome(), prior.getServerSeq());
		}
		if (op.opId() <= device.getLastSeenOpId()) {
			return persistOp(device, op, tenantId, SyncOperation.Outcome.REJECTED_STALE, actorId);
		}

		SyncOperation.Outcome outcome;
		switch (op.opType()) {
			case ASSET_CREATE -> outcome = applyCreate(op, tenantId);
			case ASSET_UPDATE -> outcome = applyUpdate(op);
			default -> outcome = SyncOperation.Outcome.REJECTED_STALE;
		}

		SyncPushResult result = persistOp(device, op, tenantId, outcome, actorId);
		device.setLastSeenOpId(op.opId());
		return result;
	}

	private SyncOperation.Outcome applyCreate(SyncPushOperation op, UUID tenantId) {
		Optional<Asset> existing = assets.findById(op.assetId());
		if (existing.isPresent()) {
			return applyUpdate(op);
		}
		Asset a = new Asset();
		a.setId(op.assetId());
		a.setTenantId(tenantId);
		applyPayload(a, op);
		a.setLifecycleStatus(AssetLifecycle.REGISTERED);
		a.setSyncVersion(1L);
		assets.save(a);
		return SyncOperation.Outcome.APPLIED;
	}

	private SyncOperation.Outcome applyUpdate(SyncPushOperation op) {
		Asset existing = assets.findById(op.assetId()).orElse(null);
		if (existing == null) {
			return SyncOperation.Outcome.REJECTED_STALE;
		}
		OffsetDateTime serverUpdated = existing.getUpdatedAt();
		if (serverUpdated != null && op.clientTimestamp().isBefore(serverUpdated)) {
			return SyncOperation.Outcome.LWW_LOSER;
		}
		boolean wasConflict = serverUpdated != null && op.clientTimestamp().equals(serverUpdated);
		applyPayload(existing, op);
		existing.setSyncVersion(existing.getSyncVersion() + 1);
		assets.save(existing);
		return wasConflict ? SyncOperation.Outcome.LWW_WINNER : SyncOperation.Outcome.APPLIED;
	}

	private void applyPayload(Asset a, SyncPushOperation op) {
		JsonNode p = op.payload();
		if (p == null) return;
		if (p.hasNonNull("orgNodeId")) a.setOrgNodeId(UUID.fromString(p.get("orgNodeId").asText()));
		if (p.hasNonNull("templateId")) a.setTemplateId(UUID.fromString(p.get("templateId").asText()));
		if (p.hasNonNull("templateVersion")) a.setTemplateVersion(p.get("templateVersion").asInt());
		if (p.hasNonNull("attributes")) a.setAttributes(p.get("attributes"));
		if (p.hasNonNull("lifecycleStatus")) {
			a.setLifecycleStatus(AssetLifecycle.valueOf(p.get("lifecycleStatus").asText()));
		}
	}

	private SyncPushResult persistOp(SyncDevice device, SyncPushOperation op, UUID tenantId,
	                                 SyncOperation.Outcome outcome, UUID actorId) {
		SyncOperation record = new SyncOperation();
		record.setTenantId(tenantId);
		record.setClientId(device.getId());
		record.setOpId(op.opId());
		record.setIdempotencyKey(op.idempotencyKey());
		record.setOpType(op.opType());
		record.setAssetId(op.assetId());
		record.setPayload(op.payload());
		record.setClientTimestamp(op.clientTimestamp());
		record.setServerTimestamp(OffsetDateTime.now());
		record.setAppliedOutcome(outcome);
		SyncOperation saved = operations.saveAndFlush(record);

		if (outcome != SyncOperation.Outcome.REJECTED_STALE) {
			Asset asset = assets.findById(op.assetId()).orElse(null);
			if (asset != null) {
				asset.setLastSyncServerSeq(saved.getServerSeq());
				assets.save(asset);
			}
			publishAudit(saved, outcome, actorId);
		}
		return new SyncPushResult(saved.getOpId(), saved.getIdempotencyKey(),
				saved.getAssetId(), outcome, saved.getServerSeq());
	}

	private void publishAudit(SyncOperation op, SyncOperation.Outcome outcome, UUID actorId) {
		String type = switch (outcome) {
			case LWW_LOSER -> "ASSET_OVERWRITTEN_LWW";
			default -> "ASSET_SYNC_APPLIED";
		};
		String reason = "sync op " + op.getOpId() + " from device " + op.getClientId()
				+ " (" + outcome.name() + ")";
		AssetLifecycleEvent event = new AssetLifecycleEvent(
				UUID.randomUUID().toString(),
				op.getServerTimestamp(),
				op.getTenantId(),
				op.getAssetId(),
				type,
				null,
				null,
				null,
				reason,
				actorId);
		publisher.publish(event);
	}

	@Transactional(readOnly = true)
	public SyncPullResponse pull(long since, int limit) {
		int batch = Math.min(limit <= 0 ? MAX_PULL_BATCH : limit, MAX_PULL_BATCH);
		List<SyncOperation> ops = operations
				.findByServerSeqGreaterThanOrderByServerSeqAsc(since, PageRequest.of(0, batch));
		List<SyncDelta> deltas = ops.stream().map(o -> new SyncDelta(
				o.getServerSeq(), o.getAssetId(), o.getOpType(), o.getPayload(),
				o.getServerTimestamp(), o.getAppliedOutcome())).toList();
		long nextSince = ops.isEmpty() ? since : ops.get(ops.size() - 1).getServerSeq();
		return new SyncPullResponse(deltas, nextSince);
	}

	public static class DeviceNotRegisteredException extends RuntimeException {
		public DeviceNotRegisteredException(UUID id) {
			super("Sync device not registered: " + id);
		}
	}
}
