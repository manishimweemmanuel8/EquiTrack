package rw.equitrack.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import rw.equitrack.auth.audit.AuditTrail;
import rw.equitrack.auth.lifecycle.Invitation;
import rw.equitrack.auth.lifecycle.InvitationService;
import rw.equitrack.auth.web.dto.AccountDtos.AcceptInvitationRequest;
import rw.equitrack.auth.web.dto.AccountDtos.CreateInvitationRequest;
import rw.equitrack.auth.web.dto.AccountDtos.InvitationResponse;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class InvitationController {

	private final InvitationService invitations;
	private final AuditTrail audit;

	public InvitationController(InvitationService invitations, AuditTrail audit) {
		this.invitations = invitations;
		this.audit = audit;
	}

	@PostMapping("/admin/invitations")
	@PreAuthorize("hasAnyRole('SYS_ADMIN','TENANT_ADMIN')")
	public ResponseEntity<InvitationResponse> create(@AuthenticationPrincipal Jwt jwt,
	                                                 @Valid @RequestBody CreateInvitationRequest req) {
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		UUID invitedBy = UUID.fromString(jwt.getSubject());
		try {
			InvitationService.Created created = invitations.create(
					tenantId, invitedBy, req.email(), req.displayName(), req.roleId(), req.scopeRoot());
			audit.record("invitation.create", "invitation", created.invitation().getId().toString(),
					Map.of("email", req.email(), "roleId", req.roleId().toString(),
							"scopeRoot", req.scopeRoot()));
			return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created.invitation(), created.acceptUrl()));
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
	}

	@GetMapping("/admin/invitations")
	@PreAuthorize("hasAnyRole('SYS_ADMIN','TENANT_ADMIN')")
	public List<InvitationResponse> list(@AuthenticationPrincipal Jwt jwt) {
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		return invitations.listForTenant(tenantId).stream()
				.map(i -> toResponse(i, null))
				.toList();
	}

	@DeleteMapping("/admin/invitations/{id}")
	@PreAuthorize("hasAnyRole('SYS_ADMIN','TENANT_ADMIN')")
	public ResponseEntity<Void> revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		try {
			invitations.revoke(id, tenantId);
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
		audit.record("invitation.revoke", "invitation", id.toString(), Map.of());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/invitations/accept")
	@Transactional
	public ResponseEntity<Void> accept(@Valid @RequestBody AcceptInvitationRequest req) {
		rw.equitrack.auth.domain.AppUser created;
		try {
			created = invitations.accept(req.token(), req.password());
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
		audit.record(created.getTenantId(), created.getId(), "invitation.accept", "user",
				created.getId().toString(), Map.of("email", created.getEmail()));
		return ResponseEntity.noContent().build();
	}

	private static InvitationResponse toResponse(Invitation i, String acceptUrl) {
		return new InvitationResponse(
				i.getId(), i.getTenantId(), i.getEmail(), i.getDisplayName(),
				i.getRoleId(), i.getScopeRoot(), i.status().name(),
				i.getIssuedAt().toString(), i.getExpiresAt().toString(),
				acceptUrl);
	}
}
