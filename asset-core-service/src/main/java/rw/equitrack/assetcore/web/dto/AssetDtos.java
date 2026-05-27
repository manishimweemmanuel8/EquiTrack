package rw.equitrack.assetcore.web.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public class AssetDtos {

	public record CreateAssetRequest(
			@NotNull UUID orgNodeId,
			@NotBlank String templateCode,
			@NotNull JsonNode attributes) {}

	public record CreateAssetWithKeysRequest(
			@NotNull UUID orgNodeId,
			@NotBlank String templateCode,
			@NotNull JsonNode attributes,
			@NotNull List<String> pictureKeys) {}

	public record AssetPictureDto(
			UUID id,
			String objectKey,
			String contentType,
			Long sizeBytes,
			boolean primary,
			String url) {}

	public record LifecycleActionRequest(String reason) {}

	public record TransferRequest(
			@NotNull UUID newCustodianOrgNodeId,
			String reason) {}

	public record CustodyResponse(
			UUID assetId,
			UUID custodianOrgNodeId,
			java.time.OffsetDateTime assignedAt,
			UUID assignedBy,
			String reason) {}

	public record AssetResponse(
			UUID id,
			UUID orgNodeId,
			UUID templateId,
			Integer templateVersion,
			JsonNode attributes,
			String lifecycleStatus,
			List<AssetPictureDto> pictures) {}

	public record InitiateTransferRequest(
			@NotNull UUID targetOrgNodeId,
			String reason) {}

	public record TransferResponse(
			UUID id,
			UUID assetId,
			UUID sourceOrgNodeId,
			UUID targetOrgNodeId,
			String status,
			boolean ackRequired,
			java.time.OffsetDateTime initiatedAt,
			java.time.OffsetDateTime expiresAt,
			java.time.OffsetDateTime acceptedAt,
			String reason,
			String proofObjectKey) {}

	public record AcceptTransferRequest(
			@NotBlank String proofObjectKey) {}

	public record AssetGeoResponse(
			UUID id,
			UUID orgNodeId,
			Double longitude,
			Double latitude,
			String lifecycleStatus) {}
}
