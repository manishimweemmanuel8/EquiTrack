package rw.equitrack.auth;

import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.domain.Role;
import rw.equitrack.auth.domain.UserRoleScope;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.repo.RoleRepository;
import rw.equitrack.auth.repo.UserRoleScopeRepository;
import rw.equitrack.auth.security.EquiTrackJwtIssuer;
import rw.equitrack.auth.security.ScopePolicy;
import rw.equitrack.auth.web.dto.AuthDtos.MeResponse;
import rw.equitrack.auth.web.dto.AuthDtos.TokenRequest;
import rw.equitrack.auth.web.dto.AuthDtos.TokenResponse;

import java.text.ParseException;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AuthFlowTests extends AbstractPostgresIT {

	@Autowired TestRestTemplate rest;
	@Autowired AppUserRepository users;
	@Autowired RoleRepository roles;
	@Autowired UserRoleScopeRepository grants;
	@Autowired EquiTrackJwtIssuer issuer;

	@Test
	void token_exchange_provisions_user_and_embeds_tenant_and_scopes() throws ParseException {
		UUID tenantId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();
		AppUser u = new AppUser();
		u.setId(userId);
		u.setTenantId(tenantId);
		u.setExternalSub("kc-sub-exchange-1");
		u.setEmail("admin@acme.test");
		u.setDisplayName("Acme Admin");
		users.saveAndFlush(u);

		Role role = new Role();
		role.setTenantId(tenantId);
		role.setCode("tenant_admin");
		role.setLabel("Tenant Admin");
		Role savedRole = roles.saveAndFlush(role);

		UserRoleScope grant = new UserRoleScope();
		grant.setTenantId(tenantId);
		grant.setUserId(userId);
		grant.setRoleId(savedRole.getId());
		grant.setScopeRoot("rw.kigali");
		grants.saveAndFlush(grant);

		TokenRequest req = new TokenRequest("kc-sub-exchange-1", "admin@acme.test",
				"Acme Admin", tenantId);
		ResponseEntity<TokenResponse> res = rest.postForEntity("/token", req, TokenResponse.class);
		assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
		assertThat(res.getBody()).isNotNull();

		JWTClaimsSet claims = issuer.verify(res.getBody().token());
		assertThat(UUID.fromString(claims.getStringClaim("tenant_id"))).isEqualTo(tenantId);
		assertThat(claims.getStringClaim("email")).isEqualTo("admin@acme.test");
		assertThat(claims.getStringListClaim("scope_roots")).containsExactly("rw.kigali");
	}

	@Test
	void scope_root_enforcement_rejects_out_of_scope_path() {
		// Grant covers rw.kigali — must NOT cover rw.huye.
		List<String> grants = List.of("rw.kigali");
		assertThat(ScopePolicy.covers(grants, "rw.kigali")).isTrue();
		assertThat(ScopePolicy.covers(grants, "rw.kigali.gasabo")).isTrue();
		assertThat(ScopePolicy.covers(grants, "rw.huye")).isFalse();
		assertThat(ScopePolicy.covers(grants, "rw")).isFalse();
		assertThat(ScopePolicy.covers(grants, "rw.kigali_other")).isFalse();
	}

	@Test
	void me_returns_claims_when_authorization_header_carries_valid_jwt() {
		UUID userId = UUID.randomUUID();
		UUID tenantId = UUID.randomUUID();
		String token = issuer.issue(userId, tenantId, "user@x.test",
				List.of("tenant_admin"), List.of("rw.kigali"));

		HttpHeaders headers = new HttpHeaders();
		headers.setBearerAuth(token);
		ResponseEntity<MeResponse> res = rest.exchange("/me", HttpMethod.GET,
				new HttpEntity<>(headers), MeResponse.class);
		assertThat(res.getStatusCode().is2xxSuccessful()).isTrue();
		assertThat(res.getBody()).isNotNull();
		assertThat(res.getBody().tenantId()).isEqualTo(tenantId);
		assertThat(res.getBody().scopeRoots()).containsExactly("rw.kigali");
	}
}
