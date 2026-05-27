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
