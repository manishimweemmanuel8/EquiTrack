package rw.equitrack.organization.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.organization.domain.OrgNode;
import rw.equitrack.organization.domain.OrgTier;
import rw.equitrack.organization.domain.Tenant;
import rw.equitrack.organization.events.OrganizationEventPublisher;
import rw.equitrack.organization.repo.OrgNodeRepository;
import rw.equitrack.organization.repo.OrgTierRepository;
import rw.equitrack.organization.repo.TenantRepository;
import rw.equitrack.organization.web.dto.OnboardingDtos.OnboardTenantRequest;
import rw.equitrack.organization.web.dto.OnboardingDtos.OnboardTenantResponse;
import rw.equitrack.organization.web.dto.OnboardingDtos.TierSpec;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Creates a Tenant + its OrgTiers + the root OrgNode in a single transaction.
 * The first TENANT_ADMIN user is bootstrapped by auth-service via a follow-up
 * call from the platform-admin UI; this service owns only the organization
 * schema. Hibernate tenant-filter is pinned for the duration of the call so
 * tier/node inserts pass the @Filter("tenantFilter") condition.
 */
@Service
public class OnboardingService {

	private final TenantRepository tenants;
	private final OrgTierRepository tiers;
	private final OrgNodeRepository nodes;
	private final OrganizationEventPublisher events;

	public OnboardingService(TenantRepository tenants,
	                         OrgTierRepository tiers,
	                         OrgNodeRepository nodes,
	                         OrganizationEventPublisher events) {
		this.tenants = tenants;
		this.tiers = tiers;
		this.nodes = nodes;
		this.events = events;
	}

	@Transactional
	public OnboardTenantResponse onboard(OnboardTenantRequest req) {
		tenants.findByCode(req.code()).ifPresent(t -> {
			throw new IllegalArgumentException("Tenant code already in use: " + req.code());
		});

		Tenant tenant = new Tenant();
		tenant.setCode(req.code());
		tenant.setDisplayName(req.displayName());
		Tenant savedTenant = tenants.save(tenant);
		events.tenantCreated(savedTenant.getId());

		UUID previousContext = TenantContext.getOrNull();
		TenantContext.set(savedTenant.getId());
		try {
			List<UUID> tierIds = new ArrayList<>();
			UUID rootTierId = null;
			for (TierSpec spec : req.tiers()) {
				OrgTier tier = new OrgTier();
				tier.setTenantId(savedTenant.getId());
				tier.setDepth(spec.depth());
				tier.setCode(spec.code());
				tier.setLabel(spec.label());
				tier.setAllowSkip(spec.allowSkip());
				OrgTier saved = tiers.save(tier);
				tierIds.add(saved.getId());
				events.tierConfigured(savedTenant.getId(), saved.getId(), saved.getCode());
				if (saved.getCode().equalsIgnoreCase(req.rootNode().tierCode())) {
					rootTierId = saved.getId();
				}
			}
			if (rootTierId == null) {
				throw new IllegalArgumentException(
						"rootNode.tierCode must reference one of the supplied tiers");
			}

			OrgNode root = new OrgNode();
			root.setTenantId(savedTenant.getId());
			root.setParentId(null);
			root.setTierId(rootTierId);
			root.setCode(req.rootNode().code());
			root.setName(req.rootNode().name());
			root.setPath(sanitize(req.rootNode().code()));
			OrgNode savedRoot = nodes.save(root);
			events.nodeCreated(savedTenant.getId(), savedRoot.getId(), savedRoot.getPath());

			return new OnboardTenantResponse(
					savedTenant.getId(), savedTenant.getCode(),
					savedRoot.getId(), savedRoot.getPath(), tierIds);
		} finally {
			if (previousContext == null) {
				TenantContext.clear();
			} else {
				TenantContext.set(previousContext);
			}
		}
	}

	private static String sanitize(String code) {
		return code.toLowerCase().replaceAll("[^a-z0-9_]", "_");
	}
}
