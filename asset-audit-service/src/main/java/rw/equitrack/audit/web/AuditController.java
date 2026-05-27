package rw.equitrack.audit.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.audit.domain.AuditEvent;
import rw.equitrack.audit.repo.AuditEventRepository;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/audit")
public class AuditController {

	private final AuditEventRepository repo;

	public AuditController(AuditEventRepository repo) {
		this.repo = repo;
	}

	@GetMapping("/assets/{assetId}")
	public ResponseEntity<List<AuditEvent>> timeline(
			@PathVariable UUID assetId,
			@RequestHeader("X-Tenant-Id") UUID tenantId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "100") int size) {
		List<AuditEvent> events = repo
				.findByTenantIdAndAssetIdOrderByOccurredAtDesc(tenantId, assetId, PageRequest.of(page, size))
				.getContent();
		return ResponseEntity.ok(events);
	}
}
