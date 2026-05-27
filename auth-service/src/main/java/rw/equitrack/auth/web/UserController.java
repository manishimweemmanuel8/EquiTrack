package rw.equitrack.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.domain.UserRoleScope;
import rw.equitrack.auth.events.AuthEventPublisher;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.repo.UserRoleScopeRepository;
import rw.equitrack.auth.security.RefreshTokenService;
import rw.equitrack.auth.web.dto.AuthDtos.CreateGrantRequest;
import rw.equitrack.auth.web.dto.AuthDtos.CreateUserRequest;
import rw.equitrack.auth.web.dto.AuthDtos.GrantResponse;
import rw.equitrack.auth.web.dto.AuthDtos.SetPasswordRequest;
import rw.equitrack.auth.web.dto.AuthDtos.UserDetailResponse;
import rw.equitrack.auth.web.dto.AuthDtos.UserResponse;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Admin endpoints. SYS_ADMIN (system-wide) or TENANT_ADMIN (tenant-scoped)
 * can manage users. Tenant scoping is currently advisory — refine when
 * tenant-aware ScopePolicy lands on these endpoints.
 */
@RestController
@RequestMapping("/admin/users")
@PreAuthorize("hasAnyRole('SYS_ADMIN','TENANT_ADMIN')")
public class UserController {

	private final AppUserRepository users;
	private final UserRoleScopeRepository grants;
	private final PasswordEncoder encoder;
	private final AuthEventPublisher events;
	private final RefreshTokenService refreshTokens;
	private final AuditTrail audit;

	public UserController(AppUserRepository users, UserRoleScopeRepository grants,
	                      PasswordEncoder encoder, AuthEventPublisher events,
	                      RefreshTokenService refreshTokens, AuditTrail audit) {
		this.users = users;
		this.grants = grants;
		this.encoder = encoder;
		this.audit = audit;
		this.events = events;
		this.refreshTokens = refreshTokens;
	}

	@GetMapping
	public List<UserResponse> list(@AuthenticationPrincipal Jwt jwt) {
		boolean sysAdmin = jwt.getClaimAsStringList("roles").contains("SYS_ADMIN");
		if (sysAdmin) {
			return users.findAll().stream().map(UserController::toResponse).toList();
		}
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		return users.findByTenantIdOrderByEmailAsc(tenantId).stream()
				.map(UserController::toResponse).toList();
	}

	@GetMapping("/{id}")
	public UserDetailResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		AppUser user = loadOwned(jwt, id);
		List<GrantResponse> grantList = grants.findByUserId(user.getId()).stream()
				.map(g -> new GrantResponse(g.getId(), g.getUserId(), g.getRoleId(), g.getScopeRoot()))
				.toList();
		return new UserDetailResponse(
				user.getId(), user.getTenantId(), user.getEmail(), user.getDisplayName(),
				user.getStatus(),
				user.getEmailVerifiedAt() != null,
				user.isMfaEnabled(),
				grantList);
	}

	@GetMapping("/{id}/grants")
	public List<GrantResponse> listGrants(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		AppUser user = loadOwned(jwt, id);
		return grants.findByUserId(user.getId()).stream()
				.map(g -> new GrantResponse(g.getId(), g.getUserId(), g.getRoleId(), g.getScopeRoot()))
				.toList();
	}

	@DeleteMapping("/{id}/grants/{grantId}")
	@Transactional
	public ResponseEntity<Void> revokeGrant(@AuthenticationPrincipal Jwt jwt,
	                                        @PathVariable UUID id,
	                                        @PathVariable UUID grantId) {
		AppUser user = loadOwned(jwt, id);
		UserRoleScope grant = grants.findById(grantId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!grant.getUserId().equals(user.getId())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		grants.delete(grant);
		audit.record("user.grant.revoke", "user", user.getId().toString(),
				Map.of("grantId", grant.getId().toString(), "roleId", grant.getRoleId().toString(),
						"scopeRoot", grant.getScopeRoot()));
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/disable")
	@Transactional
	public ResponseEntity<UserResponse> disablePost(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		AppUser user = loadOwned(jwt, id);
		user.setStatus("DISABLED");
		users.save(user);
		refreshTokens.revokeAllForUser(user.getId());
		audit.record("user.disable", "user", user.getId().toString(), Map.of("email", user.getEmail()));
		return ResponseEntity.ok(toResponse(user));
	}

	@PostMapping("/{id}/enable")
	@Transactional
	public ResponseEntity<UserResponse> enable(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
		AppUser user = loadOwned(jwt, id);
		user.setStatus("ACTIVE");
		user.setFailedLoginCount(0);
		user.setLockedUntil(null);
		users.save(user);
		audit.record("user.enable", "user", user.getId().toString(), Map.of("email", user.getEmail()));
		return ResponseEntity.ok(toResponse(user));
	}

	private AppUser loadOwned(Jwt jwt, UUID id) {
		AppUser user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		boolean sysAdmin = jwt.getClaimAsStringList("roles").contains("SYS_ADMIN");
		if (!sysAdmin) {
			UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
			if (!user.getTenantId().equals(tenantId)) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN);
			}
		}
		return user;
	}

	@PostMapping
	@Transactional
	public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {
		users.findByEmailIgnoreCase(req.email()).ifPresent(u -> {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
		});
		AppUser u = new AppUser();
		u.setTenantId(req.tenantId());
		u.setEmail(req.email());
		u.setDisplayName(req.displayName());
		u.setPasswordHash(encoder.encode(req.password()));
		AppUser saved = users.save(u);
		events.userProvisioned(saved.getTenantId(), saved.getId(), saved.getEmail());
		audit.record("user.create", "user", saved.getId().toString(),
				Map.of("email", saved.getEmail(), "tenantId", saved.getTenantId().toString()));
		return ResponseEntity.created(URI.create("/admin/users/" + saved.getId()))
				.body(toResponse(saved));
	}

	@PutMapping("/{id}/password")
	@Transactional
	public ResponseEntity<Void> setPassword(@PathVariable UUID id,
	                                        @Valid @RequestBody SetPasswordRequest req) {
		AppUser user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		user.setPasswordHash(encoder.encode(req.password()));
		user.setFailedLoginCount(0);
		user.setLockedUntil(null);
		users.save(user);
		refreshTokens.revokeAllForUser(id);
		audit.record("user.password.set", "user", user.getId().toString(), Map.of());
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	@Transactional
	public ResponseEntity<Void> disable(@PathVariable UUID id) {
		AppUser user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		user.setStatus("DISABLED");
		users.save(user);
		refreshTokens.revokeAllForUser(id);
		audit.record("user.disable", "user", user.getId().toString(), Map.of("email", user.getEmail()));
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/grants")
	@Transactional
	public ResponseEntity<GrantResponse> addGrant(@PathVariable UUID id,
	                                              @Valid @RequestBody CreateGrantRequest req) {
		AppUser user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		UserRoleScope grant = new UserRoleScope();
		grant.setTenantId(user.getTenantId());
		grant.setUserId(id);
		grant.setRoleId(req.roleId());
		grant.setScopeRoot(req.scopeRoot());
		UserRoleScope saved = grants.save(grant);
		events.grantChanged(user.getTenantId(), id, saved.getRoleId(), saved.getScopeRoot());
		audit.record("user.grant.add", "user", id.toString(),
				Map.of("grantId", saved.getId().toString(), "roleId", saved.getRoleId().toString(),
						"scopeRoot", saved.getScopeRoot()));
		return ResponseEntity.created(URI.create("/admin/users/" + id + "/grants/" + saved.getId()))
				.body(new GrantResponse(saved.getId(), id, saved.getRoleId(), saved.getScopeRoot()));
	}

	private static UserResponse toResponse(AppUser u) {
		return new UserResponse(u.getId(), u.getTenantId(), u.getEmail(), u.getDisplayName(), u.getStatus());
	}
}
