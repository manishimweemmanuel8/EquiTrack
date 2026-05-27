package rw.equitrack.organization.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PatchMapping;
import rw.equitrack.organization.domain.Tenant;
import rw.equitrack.organization.events.OrganizationEventPublisher;
import rw.equitrack.organization.repo.TenantRepository;
import rw.equitrack.organization.security.PlatformRoleContext;
import rw.equitrack.organization.service.OnboardingService;
import rw.equitrack.organization.web.dto.OnboardingDtos.OnboardTenantRequest;
import rw.equitrack.organization.web.dto.OnboardingDtos.OnboardTenantResponse;
import rw.equitrack.organization.web.dto.TenantDtos.CreateTenantRequest;
import rw.equitrack.organization.web.dto.TenantDtos.TenantResponse;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/tenants")
public class TenantController {

	private final TenantRepository tenants;
	private final OrganizationEventPublisher events;
	private final OnboardingService onboarding;

	public TenantController(TenantRepository tenants,
	                        OrganizationEventPublisher events,
	                        OnboardingService onboarding) {
		this.tenants = tenants;
		this.events = events;
		this.onboarding = onboarding;
	}

	@PostMapping
	@Transactional
	public ResponseEntity<TenantResponse> create(@Valid @RequestBody CreateTenantRequest req,
	                                             HttpServletRequest http) {
		if (!PlatformRoleContext.isSysAdmin(http)) {
			return ResponseEntity.status(403).build();
		}
		Tenant t = new Tenant();
		t.setCode(req.code());
		t.setDisplayName(req.displayName());
		Tenant saved = tenants.save(t);
		events.tenantCreated(saved.getId());
		return ResponseEntity.created(URI.create("/tenants/" + saved.getId())).body(toResponse(saved));
	}

	@PostMapping("/onboard")
	public ResponseEntity<?> onboard(@Valid @RequestBody OnboardTenantRequest req,
	                                 HttpServletRequest http) {
		if (!PlatformRoleContext.isSysAdmin(http)) {
			return ResponseEntity.status(403).build();
		}
		try {
			OnboardTenantResponse res = onboarding.onboard(req);
			return ResponseEntity.created(URI.create("/tenants/" + res.tenantId())).body(res);
		} catch (IllegalArgumentException e) {
			HttpStatus status = e.getMessage() != null && e.getMessage().contains("already in use")
					? HttpStatus.CONFLICT
					: HttpStatus.BAD_REQUEST;
			return ResponseEntity.status(status).body(Map.of("message", String.valueOf(e.getMessage())));
		}
	}

	@GetMapping
	public ResponseEntity<List<TenantResponse>> list(HttpServletRequest http) {
		if (!PlatformRoleContext.isSysAdmin(http)) {
			return ResponseEntity.status(403).build();
		}
		return ResponseEntity.ok(tenants.findAll().stream().map(this::toResponse).toList());
	}

	@GetMapping("/{id}")
	public ResponseEntity<TenantResponse> get(@PathVariable UUID id) {
		return tenants.findById(id)
				.map(t -> ResponseEntity.ok(toResponse(t)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@PatchMapping("/{id}/deactivate")
	@Transactional
	public ResponseEntity<?> deactivate(@PathVariable UUID id, HttpServletRequest http) {
		return changeStatus(id, "INACTIVE", http);
	}

	@PatchMapping("/{id}/activate")
	@Transactional
	public ResponseEntity<?> activate(@PathVariable UUID id, HttpServletRequest http) {
		return changeStatus(id, "ACTIVE", http);
	}

	private ResponseEntity<?> changeStatus(UUID id, String newStatus, HttpServletRequest http) {
		if (!PlatformRoleContext.isSysAdmin(http)) {
			return ResponseEntity.status(403).build();
		}
		return tenants.findById(id)
				.map(t -> {
					if (newStatus.equals(t.getStatus())) {
						return ResponseEntity.ok(toResponse(t));
					}
					t.setStatus(newStatus);
					Tenant saved = tenants.save(t);
					events.tenantStatusChanged(saved.getId(), newStatus);
					return ResponseEntity.ok(toResponse(saved));
				})
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	private TenantResponse toResponse(Tenant t) {
		return new TenantResponse(t.getId(), t.getCode(), t.getDisplayName(), t.getStatus());
	}
}
