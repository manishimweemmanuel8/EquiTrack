package rw.equitrack.organization.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
import rw.equitrack.organization.domain.OrgTier;
import rw.equitrack.organization.events.OrganizationEventPublisher;
import rw.equitrack.organization.repo.OrgNodeRepository;
import rw.equitrack.organization.repo.OrgTierRepository;
import rw.equitrack.organization.web.dto.OrgTierDtos.CreateTierRequest;
import rw.equitrack.organization.web.dto.OrgTierDtos.TierResponse;
import rw.equitrack.organization.web.dto.OrgTierDtos.UpdateTierRequest;
import rw.equitrack.shared.tenant.TenantContext;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/tenants/{tenantId}/tiers")
public class OrgTierController {

	private final OrgTierRepository tiers;
	private final OrgNodeRepository nodes;
	private final OrganizationEventPublisher events;

	public OrgTierController(OrgTierRepository tiers, OrgNodeRepository nodes,
	                         OrganizationEventPublisher events) {
		this.tiers = tiers;
		this.nodes = nodes;
		this.events = events;
	}

	@GetMapping
	public ResponseEntity<List<TierResponse>> list(@PathVariable UUID tenantId) {
		assertTenant(tenantId);
		return ResponseEntity.ok(tiers.findByTenantIdOrderByDepthAsc(tenantId).stream()
				.map(OrgTierController::toResponse).toList());
	}

	@GetMapping("/{id}")
	public ResponseEntity<TierResponse> get(@PathVariable UUID tenantId, @PathVariable UUID id) {
		assertTenant(tenantId);
		OrgTier tier = loadOwned(tenantId, id);
		return ResponseEntity.ok(toResponse(tier));
	}

	@PostMapping
	@Transactional
	public ResponseEntity<TierResponse> create(@PathVariable UUID tenantId,
	                                           @Valid @RequestBody CreateTierRequest req) {
		assertTenant(tenantId);
		OrgTier tier = new OrgTier();
		tier.setTenantId(tenantId);
		tier.setDepth(req.depth());
		tier.setCode(req.code());
		tier.setLabel(req.label());
		tier.setAllowSkip(req.allowSkip());
		tier.setKind(req.kind() == null ? "GENERIC" : req.kind());
		OrgTier saved = tiers.save(tier);
		events.tierConfigured(tenantId, saved.getId(), saved.getCode());
		return ResponseEntity.created(URI.create("/tenants/" + tenantId + "/tiers/" + saved.getId()))
				.body(toResponse(saved));
	}

	@PutMapping("/{id}")
	@Transactional
	public ResponseEntity<TierResponse> update(@PathVariable UUID tenantId,
	                                           @PathVariable UUID id,
	                                           @Valid @RequestBody UpdateTierRequest req) {
		assertTenant(tenantId);
		OrgTier tier = loadOwned(tenantId, id);
		tier.setLabel(req.label());
		tier.setAllowSkip(req.allowSkip());
		if (req.kind() != null) {
			tier.setKind(req.kind());
		}
		OrgTier saved = tiers.save(tier);
		events.tierConfigured(tenantId, saved.getId(), saved.getCode());
		return ResponseEntity.ok(toResponse(saved));
	}

	@DeleteMapping("/{id}")
	@Transactional
	public ResponseEntity<Void> delete(@PathVariable UUID tenantId, @PathVariable UUID id) {
		assertTenant(tenantId);
		OrgTier tier = loadOwned(tenantId, id);
		if (nodes.countByTierId(id) > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Tier is still in use by nodes");
		}
		tiers.delete(tier);
		return ResponseEntity.noContent().build();
	}

	private void assertTenant(UUID tenantId) {
		UUID ctx = TenantContext.get();
		if (ctx == null || !ctx.equals(tenantId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
	}

	private OrgTier loadOwned(UUID tenantId, UUID id) {
		OrgTier tier = tiers.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!tier.getTenantId().equals(tenantId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		return tier;
	}

	private static TierResponse toResponse(OrgTier t) {
		return new TierResponse(t.getId(), t.getDepth(), t.getCode(), t.getLabel(),
				t.isAllowSkip(), t.getKind());
	}
}
