package rw.equitrack.organization;

import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.organization.domain.OrgNode;
import rw.equitrack.organization.domain.OrgTier;
import rw.equitrack.organization.domain.Tenant;
import rw.equitrack.organization.repo.OrgNodeRepository;
import rw.equitrack.organization.repo.OrgTierRepository;
import rw.equitrack.organization.repo.TenantRepository;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bundles the three critical Sprint 1 organization-service tests:
 *  - ltree subtree query (@>/<@)
 *  - cross-tenant isolation via Hibernate tenantFilter
 *  - atomic ltree subtree rewrite on move (ADR-012)
 */
class OrgHierarchyTests extends AbstractPostgresIT {

	@Autowired TenantRepository tenants;
	@Autowired OrgTierRepository tiers;
	@Autowired OrgNodeRepository nodes;
	@Autowired EntityManager em;
	@Autowired TestRestTemplate rest;

	@Test
	@Transactional
	void ltree_subtree_query_returns_only_descendants() {
		Tenant t = createTenant("acme-ltree", "Acme");
		OrgTier tier = createTier(t.getId(), (short) 1, "country");
		OrgNode rw = createNode(t.getId(), null, tier.getId(), "rw", "Rwanda", "rw");
		createNode(t.getId(), rw.getId(), tier.getId(), "kigali", "Kigali", "rw.kigali");
		createNode(t.getId(), rw.getId(), tier.getId(), "huye", "Huye", "rw.huye");
		createNode(t.getId(), null, tier.getId(), "ug", "Uganda", "ug");

		List<OrgNode> rwSubtree = nodes.findDescendantsOf("rw");
		assertThat(rwSubtree).extracting(OrgNode::getPath)
				.containsExactlyInAnyOrder("rw", "rw.kigali", "rw.huye");
	}

	@Test
	@Transactional
	void cross_tenant_filter_hides_other_tenants_data() {
		Tenant a = createTenant("acme-iso", "Acme");
		Tenant b = createTenant("globex-iso", "Globex");
		OrgTier tierA = createTier(a.getId(), (short) 1, "country");
		OrgTier tierB = createTier(b.getId(), (short) 1, "country");
		createNode(a.getId(), null, tierA.getId(), "aa", "AcmeRoot", "aa_iso");
		createNode(b.getId(), null, tierB.getId(), "bb", "GlobexRoot", "bb_iso");

		// Activate Hibernate tenant filter for tenant A.
		TenantContext.set(a.getId());
		try {
			em.unwrap(Session.class).enableFilter("tenantFilter").setParameter("tenantId", a.getId());
			List<OrgNode> visible = nodes.findAll();
			assertThat(visible).extracting(OrgNode::getTenantId).containsOnly(a.getId());
			assertThat(visible).extracting(OrgNode::getCode).contains("aa").doesNotContain("bb");
		} finally {
			em.unwrap(Session.class).disableFilter("tenantFilter");
			TenantContext.clear();
		}
	}

	@Test
	@Transactional
	void move_subtree_rewrites_all_descendant_paths_atomically() {
		Tenant t = createTenant("acme-move", "Acme");
		OrgTier tier = createTier(t.getId(), (short) 1, "country");
		// Depth-3 subtree rooted at "rw.kigali.gasabo"
		createNode(t.getId(), null, tier.getId(), "rw", "Rwanda", "mv_rw");
		createNode(t.getId(), null, tier.getId(), "kigali", "Kigali", "mv_rw.kigali");
		createNode(t.getId(), null, tier.getId(), "gasabo", "Gasabo", "mv_rw.kigali.gasabo");
		createNode(t.getId(), null, tier.getId(), "remera", "Remera", "mv_rw.kigali.gasabo.remera");
		createNode(t.getId(), null, tier.getId(), "kacyiru", "Kacyiru", "mv_rw.kigali.gasabo.kacyiru");
		// Sibling target
		createNode(t.getId(), null, tier.getId(), "huye", "Huye", "mv_rw.huye");

		int rewritten = nodes.rewriteSubtreePaths("mv_rw.kigali.gasabo", "mv_rw.huye.gasabo");
		assertThat(rewritten).isEqualTo(3);
		em.flush();
		em.clear();

		List<String> movedPaths = nodes.findDescendantsOf("mv_rw.huye").stream()
				.map(OrgNode::getPath).sorted().toList();
		assertThat(movedPaths).containsExactly(
				"mv_rw.huye",
				"mv_rw.huye.gasabo",
				"mv_rw.huye.gasabo.kacyiru",
				"mv_rw.huye.gasabo.remera");
		assertThat(nodes.findDescendantsOf("mv_rw.kigali.gasabo")).isEmpty();
	}

	@Test
	void scope_root_enforcement_rejects_out_of_scope_subtree_query() {
		Tenant t = createTenant("acme-scope", "Acme");
		OrgTier tier = createTier(t.getId(), (short) 1, "country");
		createNode(t.getId(), null, tier.getId(), "kigali", "Kigali", "scope_rw.kigali");
		createNode(t.getId(), null, tier.getId(), "huye", "Huye", "scope_rw.huye");

		HttpHeaders inScope = new HttpHeaders();
		inScope.set("X-Tenant-Id", t.getId().toString());
		inScope.set("X-Scope-Roots", "scope_rw.kigali");

		ResponseEntity<String> allowed = rest.exchange(
				"/org-nodes?root=scope_rw.kigali", HttpMethod.GET,
				new HttpEntity<>(inScope), String.class);
		assertThat(allowed.getStatusCode()).isEqualTo(HttpStatus.OK);

		HttpHeaders outOfScope = new HttpHeaders();
		outOfScope.set("X-Tenant-Id", t.getId().toString());
		outOfScope.set("X-Scope-Roots", "scope_rw.kigali");

		ResponseEntity<String> denied = rest.exchange(
				"/org-nodes?root=scope_rw.huye", HttpMethod.GET,
				new HttpEntity<>(outOfScope), String.class);
		assertThat(denied.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
	}

	// ---- helpers ----

	private Tenant createTenant(String code, String name) {
		Tenant t = new Tenant();
		t.setCode(code + "-" + UUID.randomUUID().toString().substring(0, 6));
		t.setDisplayName(name);
		return tenants.saveAndFlush(t);
	}

	private OrgTier createTier(UUID tenantId, short depth, String code) {
		OrgTier tier = new OrgTier();
		tier.setTenantId(tenantId);
		tier.setDepth(depth);
		tier.setCode(code + "-" + UUID.randomUUID().toString().substring(0, 6));
		tier.setLabel(code);
		return tiers.saveAndFlush(tier);
	}

	private OrgNode createNode(UUID tenantId, UUID parentId, UUID tierId,
	                            String code, String name, String path) {
		OrgNode n = new OrgNode();
		n.setTenantId(tenantId);
		n.setParentId(parentId);
		n.setTierId(tierId);
		n.setCode(code);
		n.setName(name);
		n.setPath(path);
		return nodes.saveAndFlush(n);
	}
}
