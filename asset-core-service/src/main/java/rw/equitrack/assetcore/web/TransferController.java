package rw.equitrack.assetcore.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.assetcore.domain.CustodyTransfer;
import rw.equitrack.assetcore.service.CustodyService;
import rw.equitrack.assetcore.web.dto.AssetDtos.AcceptTransferRequest;
import rw.equitrack.assetcore.web.dto.AssetDtos.InitiateTransferRequest;
import rw.equitrack.assetcore.web.dto.AssetDtos.TransferResponse;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
public class TransferController {

	private final CustodyService custody;

	public TransferController(CustodyService custody) {
		this.custody = custody;
	}

	@PostMapping("/assets/{id}/transfers")
	public ResponseEntity<TransferResponse> initiate(@PathVariable UUID id,
	                                                 @RequestBody InitiateTransferRequest req) {
		CustodyTransfer t = custody.initiate(id, req.targetOrgNodeId(), req.reason(), null);
		return ResponseEntity.created(URI.create("/transfers/" + t.getId())).body(toResponse(t));
	}

	@PostMapping("/transfers/{tid}/accept")
	public TransferResponse accept(@PathVariable UUID tid, @RequestBody AcceptTransferRequest req) {
		return toResponse(custody.accept(tid, null, req.proofObjectKey()));
	}

	@GetMapping("/transfers")
	public List<TransferResponse> inbox(@RequestParam(value = "target", required = false) List<UUID> targetOrgNodeIds) {
		return custody.inbox(targetOrgNodeIds).stream().map(this::toResponse).toList();
	}

	private TransferResponse toResponse(CustodyTransfer t) {
		return new TransferResponse(
				t.getId(),
				t.getAssetId(),
				t.getSourceOrgNodeId(),
				t.getTargetOrgNodeId(),
				t.getStatus().name(),
				t.isAckRequired(),
				t.getInitiatedAt(),
				t.getExpiresAt(),
				t.getAcceptedAt(),
				t.getReason(),
				t.getProofObjectKey());
	}
}
