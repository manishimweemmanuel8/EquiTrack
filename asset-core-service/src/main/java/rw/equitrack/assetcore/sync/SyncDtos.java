package rw.equitrack.assetcore.sync;

import com.fasterxml.jackson.databind.JsonNode;
import rw.equitrack.assetcore.domain.SyncOperation;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class SyncDtos {

	public record RegisterDeviceRequest(String label) {}

	public record RegisterDeviceResponse(UUID clientId, long lastSeenOpId) {}

	public record SyncPushOperation(
			long opId,
			String idempotencyKey,
			SyncOperation.OpType opType,
			UUID assetId,
			JsonNode payload,
			OffsetDateTime clientTimestamp) {}

	public record SyncPushRequest(UUID clientId, List<SyncPushOperation> operations) {}

	public record SyncPushResult(
			long opId,
			String idempotencyKey,
			UUID assetId,
			SyncOperation.Outcome outcome,
			Long serverSeq) {}

	public record SyncPushResponse(List<SyncPushResult> results) {}

	public record SyncDelta(
			long serverSeq,
			UUID assetId,
			SyncOperation.OpType opType,
			JsonNode payload,
			OffsetDateTime serverTimestamp,
			SyncOperation.Outcome outcome) {}

	public record SyncPullResponse(List<SyncDelta> deltas, long nextSince) {}

	private SyncDtos() {}
}
