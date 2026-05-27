package rw.equitrack.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import rw.equitrack.auth.audit.AuditTrail;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.domain.Role;
import rw.equitrack.auth.domain.UserRoleScope;
import rw.equitrack.auth.events.AuthEventPublisher;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.repo.RoleRepository;
import rw.equitrack.auth.repo.UserRoleScopeRepository;
import rw.equitrack.auth.web.dto.TenantBootstrapDtos.BootstrapTenantRequest;
import rw.equitrack.auth.web.dto.TenantBootstrapDtos.BootstrapTenantResponse;

import java.util.List;
import java.util.Map;

/**
 * Bootstraps a newly onboarded tenant's first administrator. Creates the
 * tenant-scoped TENANT_ADMIN role (idempotent), the AppUser, and the
 * UserRoleScope grant rooted at the tenant's org_node root path. Callable
 * only by SYS_ADMIN (platform admin) — typically the second leg of the
 * platform-admin onboarding wizard after organization-service has created
 * the tenant + tiers + root node.
 */
@RestController
@RequestMapping("/admin/tenants")
@PreAuthorize("hasRole('SYS_ADMIN')")
public class TenantBootstrapController {

	private static final List<String> TENANT_ADMIN_PERMISSIONS = List.of(
			"org:read", "org:write", "user:read", "user:write", "asset:*"
	);

	private final RoleRepository roles;
	private final AppUserRepository users;
	private final UserRoleScopeRepository grants;
	private final PasswordEncoder encoder;
	private final AuthEventPublisher events;
	private final AuditTrail audit;

	public TenantBootstrapController(RoleRepository roles,
	                                 AppUserRepository users,
	                                 UserRoleScopeRepository grants,
	                                 PasswordEncoder encoder,
	                                 AuthEventPublisher events,
	                                 AuditTrail audit) {
		this.roles = roles;
		this.users = users;
		this.grants = grants;
		this.encoder = encoder;
		this.events = events;
		this.audit = audit;
	}

	@PostMapping("/bootstrap")
	@Transactional
	public ResponseEntity<BootstrapTenantResponse> bootstrap(@Valid @RequestBody BootstrapTenantRequest req) {
		users.findByEmailIgnoreCase(req.adminEmail()).ifPresent(u -> {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
		});

		Role tenantAdmin = roles.findByTenantIdAndCode(req.tenantId(), "TENANT_ADMIN")
				.orElseGet(() -> {
					Role r = new Role();
					r.setTenantId(req.tenantId());
					r.setCode("TENANT_ADMIN");
					r.setLabel("Tenant Administrator");
					r.setPermissions(TENANT_ADMIN_PERMISSIONS);
					return roles.save(r);
				});

		AppUser admin = new AppUser();
		admin.setTenantId(req.tenantId());
		admin.setEmail(req.adminEmail());
		admin.setDisplayName(req.adminDisplayName());
		admin.setPasswordHash(encoder.encode(req.adminPassword()));
		AppUser savedAdmin = users.save(admin);
		events.userProvisioned(req.tenantId(), savedAdmin.getId(), savedAdmin.getEmail());

		UserRoleScope grant = new UserRoleScope();
		grant.setTenantId(req.tenantId());
		grant.setUserId(savedAdmin.getId());
		grant.setRoleId(tenantAdmin.getId());
		grant.setScopeRoot(req.rootNodePath());
		grants.save(grant);
		events.grantChanged(req.tenantId(), savedAdmin.getId(), tenantAdmin.getId(), req.rootNodePath());

		audit.record("tenant.bootstrap", "tenant", req.tenantId().toString(),
				Map.of("adminUserId", savedAdmin.getId().toString(),
						"adminEmail", savedAdmin.getEmail(),
						"rootNodePath", req.rootNodePath()));

		return ResponseEntity.ok(new BootstrapTenantResponse(
				req.tenantId(), savedAdmin.getId(), tenantAdmin.getId(), savedAdmin.getEmail()));
	}
}
