package rw.equitrack.assetcore.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestBody;
import rw.equitrack.assetcore.domain.Asset;
import rw.equitrack.assetcore.domain.AssetLifecycle;
import rw.equitrack.assetcore.domain.AssetPicture;
import rw.equitrack.assetcore.domain.Custody;
import rw.equitrack.assetcore.service.AssetLifecycleService;
import rw.equitrack.assetcore.service.AssetService;
import rw.equitrack.assetcore.service.CustodyService;
import rw.equitrack.assetcore.web.dto.AssetDtos.AssetPictureDto;
import rw.equitrack.assetcore.web.dto.AssetDtos.AssetResponse;
import rw.equitrack.assetcore.web.dto.AssetDtos.CreateAssetRequest;
import rw.equitrack.assetcore.web.dto.AssetDtos.CreateAssetWithKeysRequest;
import rw.equitrack.assetcore.web.dto.AssetDtos.CustodyResponse;
import rw.equitrack.assetcore.web.dto.AssetDtos.LifecycleActionRequest;
import rw.equitrack.assetcore.web.dto.AssetDtos.TransferRequest;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/assets")
public class AssetController {

	private final AssetService assets;
	private final AssetLifecycleService lifecycle;
	private final CustodyService custody;
	private final ObjectMapper objectMapper;

	public AssetController(AssetService assets,
	                       AssetLifecycleService lifecycle,
	                       CustodyService custody,
	                       ObjectMapper objectMapper) {
		this.assets = assets;
		this.lifecycle = lifecycle;
		this.custody = custody;
		this.objectMapper = objectMapper;
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<AssetResponse> createFromKeys(@RequestBody CreateAssetWithKeysRequest req) {
		Asset saved = assets.createFromKeys(req.orgNodeId(), req.templateCode(),
				req.attributes(), req.pictureKeys());
		return ResponseEntity.created(URI.create("/assets/" + saved.getId())).body(toResponse(saved));
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<AssetResponse> create(
			@RequestPart("payload") String payloadJson,
			@RequestPart("pictures") MultipartFile[] pictures) throws IOException {
		CreateAssetRequest req = objectMapper.readValue(payloadJson, CreateAssetRequest.class);
		Asset saved = assets.create(req.orgNodeId(), req.templateCode(), req.attributes(), pictures);
		return ResponseEntity.created(URI.create("/assets/" + saved.getId())).body(toResponse(saved));
	}

	@GetMapping
	public List<AssetResponse> list(@RequestParam UUID orgNodeId,
	                                @RequestParam(defaultValue = "0") int page,
	                                @RequestParam(defaultValue = "50") int size) {
		Page<Asset> pageResult = assets.listByNode(orgNodeId, PageRequest.of(page, size));
		return pageResult.getContent().stream().map(this::toResponse).toList();
	}

	@GetMapping("/{id}")
	public ResponseEntity<AssetResponse> get(@PathVariable UUID id) {
		return assets.get(id).map(a -> ResponseEntity.ok(toResponse(a)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@PostMapping("/{id}/commission")
	public AssetResponse commission(@PathVariable UUID id, @RequestBody(required = false) LifecycleActionRequest req) {
		String reason = req == null ? null : req.reason();
		return toResponse(lifecycle.transition(id, AssetLifecycle.IN_SERVICE, reason, null));
	}

	@PostMapping("/{id}/dispose")
	public AssetResponse dispose(@PathVariable UUID id, @RequestBody(required = false) LifecycleActionRequest req) {
		String reason = req == null ? null : req.reason();
		return toResponse(lifecycle.transition(id, AssetLifecycle.DISPOSED, reason, null));
	}

	@PostMapping("/{id}/write-off")
	public AssetResponse writeOff(@PathVariable UUID id, @RequestBody(required = false) LifecycleActionRequest req) {
		String reason = req == null ? null : req.reason();
		return toResponse(lifecycle.transition(id, AssetLifecycle.WRITTEN_OFF, reason, null));
	}

	@PostMapping("/{id}/transfer")
	public CustodyResponse transfer(@PathVariable UUID id, @RequestBody TransferRequest req) {
		Custody c = custody.transfer(id, req.newCustodianOrgNodeId(), req.reason(), null);
		return toCustodyResponse(c);
	}

	@GetMapping("/within-boundary")
	public List<AssetResponse> withinBoundary(@RequestParam UUID orgNodeId) {
		return assets.findWithinBoundary(orgNodeId).stream().map(this::toResponse).toList();
	}

	@GetMapping("/{id}/custody")
	public ResponseEntity<CustodyResponse> custody(@PathVariable UUID id) {
		return custody.get(id).map(c -> ResponseEntity.ok(toCustodyResponse(c)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	private CustodyResponse toCustodyResponse(Custody c) {
		return new CustodyResponse(c.getAssetId(), c.getCustodianOrgNodeId(),
				c.getAssignedAt(), c.getAssignedBy(), c.getReason());
	}

	private AssetResponse toResponse(Asset a) {
		List<AssetPictureDto> pics = a.getPictures() == null ? List.of()
				: a.getPictures().stream().map(this::toPictureDto).toList();
		JsonNode attrs = a.getAttributes();
		return new AssetResponse(a.getId(), a.getOrgNodeId(), a.getTemplateId(),
				a.getTemplateVersion(), attrs, a.getLifecycleStatus().name(), pics);
	}

	private AssetPictureDto toPictureDto(AssetPicture p) {
		return new AssetPictureDto(p.getId(), p.getObjectKey(), p.getContentType(),
				p.getSizeBytes(), p.isPrimary(),
				"/api/media/asset-pictures/objects/" + p.getObjectKey());
	}
}
