package rw.equitrack.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import com.sun.net.httpserver.HttpServer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots the gateway and points the /api/org/** route at a tiny stub HTTP
 * server that echoes the X-Tenant-Id header it received, then asserts:
 *   - missing token → 401
 *   - invalid token → 401
 *   - valid token   → 200 + X-Tenant-Id propagated downstream
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class GatewayJwtTests {

	private static final String SECRET = "test-secret-test-secret-test-secret-test-secret-32bytes-min!!";
	private static HttpServer downstream;

	@BeforeAll
	static void startDownstream() throws IOException {
		downstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		downstream.createContext("/", ex -> {
			String tenant = ex.getRequestHeaders().getFirst("X-Tenant-Id");
			byte[] body = ("tenant=" + (tenant == null ? "" : tenant)).getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("X-Echo-Tenant", tenant == null ? "" : tenant);
			ex.sendResponseHeaders(200, body.length);
			ex.getResponseBody().write(body);
			ex.close();
		});
		downstream.start();
	}

	@AfterAll
	static void stopDownstream() {
		if (downstream != null) downstream.stop(0);
	}

	@DynamicPropertySource
	static void props(DynamicPropertyRegistry r) {
		r.add("equitrack.jwt.secret", () -> SECRET);
		r.add("ORG_SERVICE_URI", () -> "http://127.0.0.1:" + downstream.getAddress().getPort());
		r.add("AUTH_SERVICE_URI", () -> "http://127.0.0.1:" + downstream.getAddress().getPort());
	}

	@Autowired WebTestClient web;

	@Test
	void missing_token_returns_401() {
		web.get().uri("/api/org/anything").exchange().expectStatus().isUnauthorized();
	}

	@Test
	void invalid_token_returns_401() {
		web.get().uri("/api/org/anything")
				.header("Authorization", "Bearer not-a-real-jwt")
				.exchange().expectStatus().isUnauthorized();
	}

	@Test
	void valid_token_propagates_x_tenant_id_to_downstream() throws Exception {
		UUID tenant = UUID.randomUUID();
		String token = signValid(tenant.toString(), "user-1");
		web.get().uri("/api/org/anything")
				.header("Authorization", "Bearer " + token)
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals("X-Echo-Tenant", tenant.toString());
	}

	@Test
	void public_path_token_endpoint_bypasses_jwt_check() {
		// /api/auth/token reaches the downstream stub without an Authorization header.
		web.post().uri("/api/auth/token")
				.bodyValue("{}")
				.exchange()
				.expectStatus().isOk();
	}

	private static String signValid(String tenantId, String sub) throws Exception {
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.subject(sub)
				.issuer("equitrack-auth-test")
				.issueTime(Date.from(Instant.now()))
				.expirationTime(Date.from(Instant.now().plusSeconds(60)))
				.claim("tenant_id", tenantId)
				.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		jwt.sign(new MACSigner(SECRET.getBytes(StandardCharsets.UTF_8)));
		return jwt.serialize();
	}
}
