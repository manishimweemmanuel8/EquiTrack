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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import rw.equitrack.auth.audit.AuditTrail;
import rw.equitrack.auth.domain.Role;
import rw.equitrack.auth.repo.RoleRepository;
import rw.equitrack.auth.repo.UserRoleScopeRepository;
import rw.equitrack.auth.web.dto.RoleDtos.CreateRoleRequest;
import rw.equitrack.auth.web.dto.RoleDtos.RoleResponse;
import rw.equitrack.auth.web.dto.RoleDtos.UpdateRoleRequest;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/admin/roles")
@PreAuthorize("hasAnyRole('SYS_ADMIN','TENANT_ADMIN')")
public class RoleController {

	private static final List<String> PROTECTED_CODES = List.of("SYS_ADMIN", "TENANT_ADMIN");

	private final RoleRepository roles;
	private final UserRoleScopeRepository grants;
	private final AuditTrail audit;

	public RoleController(RoleRepository roles, UserRoleScopeRepository grants, AuditTrail audit) {
		this.roles = roles;
		this.grants = grants;
		this.audit = audit;
	}

	@GetMapping
	public List<RoleResponse> list(@AuthenticationPrincipal Jwt jwt) {
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		return roles.findByTenantIdOrderByCodeAsc(tenantId).stream()
				.map(this::toResponse)
				.toList();
	}

	@GetMapping("/{id}")
	public RoleResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		Role role = loadOwned(jwt, id);
		return toResponse(role);
	}

	@PostMapping
	@Transactional
	public ResponseEntity<RoleResponse> create(@AuthenticationPrincipal Jwt jwt,
	                                           @Valid @RequestBody CreateRoleRequest req) {
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		roles.findByTenantIdAndCode(tenantId, req.code()).ifPresent(r -> {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Role code already exists");
		});
		Role r = new Role();
		r.setTenantId(tenantId);
		r.setCode(req.code());
		r.setLabel(req.label());
		r.setPermissions(req.permissions() == null ? List.of() : req.permissions());
		Role saved = roles.save(r);
		audit.record("role.create", "role", saved.getId().toString(),
				Map.of("code", saved.getCode(), "permissions", saved.getPermissions()));
		return ResponseEntity.created(URI.create("/admin/roles/" + saved.getId())).body(toResponse(saved));
	}

	@PutMapping("/{id}")
	@Transactional
	public RoleResponse update(@AuthenticationPrincipal Jwt jwt,
	                           @PathVariable UUID id,
	                           @Valid @RequestBody UpdateRoleRequest req) {
		Role role = loadOwned(jwt, id);
		role.setLabel(req.label());
		role.setPermissions(req.permissions() == null ? List.of() : req.permissions());
		Role saved = roles.save(role);
		audit.record("role.update", "role", saved.getId().toString(),
				Map.of("code", saved.getCode(), "permissions", saved.getPermissions()));
		return toResponse(saved);
	}

	@DeleteMapping("/{id}")
	@Transactional
	public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		Role role = loadOwned(jwt, id);
		if (PROTECTED_CODES.contains(role.getCode())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Built-in role cannot be deleted");
		}
		if (grants.countByRoleId(id) > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Role is still assigned to users");
		}
		roles.delete(role);
		audit.record("role.delete", "role", role.getId().toString(),
				Map.of("code", role.getCode()));
		return ResponseEntity.noContent().build();
	}

	private Role loadOwned(Jwt jwt, UUID id) {
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		Role role = roles.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		boolean sysAdmin = jwt.getClaimAsStringList("roles").contains("SYS_ADMIN");
		if (!sysAdmin && !role.getTenantId().equals(tenantId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		return role;
	}

	private RoleResponse toResponse(Role r) {
		return new RoleResponse(
				r.getId(), r.getTenantId(), r.getCode(), r.getLabel(),
				r.getPermissions(), grants.countByRoleId(r.getId()));
	}
}
