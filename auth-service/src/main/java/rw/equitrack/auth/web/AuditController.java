package rw.equitrack.auth.web;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.equitrack.auth.audit.AuditEventEntity;
import rw.equitrack.auth.audit.AuditEventRepository;
import rw.equitrack.auth.web.dto.AuditDtos.AuditEventResponse;
import rw.equitrack.auth.web.dto.AuditDtos.AuditPageResponse;

import java.time.OffsetDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/admin/audit")
@PreAuthorize("hasAnyRole('SYS_ADMIN','TENANT_ADMIN')")
public class AuditController {

	private static final int MAX_SIZE = 200;

	private final AuditEventRepository repo;

	public AuditController(AuditEventRepository repo) {
		this.repo = repo;
	}

	@GetMapping
	public AuditPageResponse search(
			@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) UUID actor,
			@RequestParam(required = false) String action,
			@RequestParam(required = false) OffsetDateTime from,
			@RequestParam(required = false) OffsetDateTime to,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "50") int size) {
		boolean sysAdmin = jwt.getClaimAsStringList("roles").contains("SYS_ADMIN");
		UUID tenantFilter = sysAdmin ? null : UUID.fromString(jwt.getClaimAsString("tenant_id"));

		int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
		Page<AuditEventEntity> result = repo.search(
				tenantFilter, actor, action, from, to,
				PageRequest.of(Math.max(page, 0), safeSize));

		return new AuditPageResponse(
				result.getContent().stream().map(AuditController::toResponse).toList(),
				result.getNumber(),
				result.getSize(),
				result.getTotalElements(),
				result.getTotalPages());
	}

	private static AuditEventResponse toResponse(AuditEventEntity e) {
		return new AuditEventResponse(
				e.getId(), e.getTenantId(), e.getActorUserId(), e.getAction(),
				e.getTargetType(), e.getTargetId(), e.getPayload(), e.getIp(),
				e.getOccurredAt());
	}
}
