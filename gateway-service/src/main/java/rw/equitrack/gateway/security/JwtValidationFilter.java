package rw.equitrack.gateway.security;

import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;

/**
 * Validates the EquiTrack JWT (HS256) on every request that isn't on the
 * public allowlist, extracts tenant_id, and rewrites the downstream request
 * to carry X-Tenant-Id. Downstream services trust the header because nothing
 * else in the network path can set it. Sprint 9+ replaces HS256 with RS256
 * served via Vault PKI + cached JWKS.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtValidationFilter implements GlobalFilter, Ordered {

	private static final Set<String> PUBLIC_PREFIXES = Set.of(
			"/actuator",
			"/api/auth/token", "/api/auth/login", "/api/auth/refresh",
			"/api/auth/account/password/forgot",
			"/api/auth/account/password/reset",
			"/api/auth/account/email/verify/confirm",
			"/api/auth/invitations/accept"
	);

	private final MACVerifier verifier;

	public JwtValidationFilter(JwtProperties props) throws Exception {
		this.verifier = new MACVerifier(props.secret().getBytes(StandardCharsets.UTF_8));
	}

	@Override
	public int getOrder() {
		return -100;
	}

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		String path = exchange.getRequest().getURI().getPath();
		if (isPublic(path)) {
			return chain.filter(exchange);
		}
		String auth = exchange.getRequest().getHeaders().getFirst("Authorization");
		if (auth == null || !auth.startsWith("Bearer ")) {
			return reject(exchange, HttpStatus.UNAUTHORIZED);
		}
		try {
			SignedJWT jwt = SignedJWT.parse(auth.substring("Bearer ".length()).trim());
			if (!jwt.verify(verifier)) {
				return reject(exchange, HttpStatus.UNAUTHORIZED);
			}
			JWTClaimsSet claims = jwt.getJWTClaimsSet();
			if (claims.getExpirationTime() == null
					|| claims.getExpirationTime().toInstant().isBefore(Instant.now())) {
				return reject(exchange, HttpStatus.UNAUTHORIZED);
			}
			String tenantId = claims.getStringClaim("tenant_id");
			if (tenantId == null || tenantId.isBlank()) {
				return reject(exchange, HttpStatus.FORBIDDEN);
			}
			@SuppressWarnings("unchecked")
			java.util.List<String> scopeRoots = (java.util.List<String>) claims.getClaim("scope_roots");
			String scopeHeader = scopeRoots == null ? "" : String.join(",", scopeRoots);
			@SuppressWarnings("unchecked")
			java.util.List<String> roles = (java.util.List<String>) claims.getClaim("roles");
			String rolesHeader = roles == null ? "" : String.join(",", roles);
			ServerHttpRequest mutated = exchange.getRequest().mutate()
					.header("X-Tenant-Id", tenantId)
					.header("X-User-Id", claims.getSubject())
					.header("X-Scope-Roots", scopeHeader)
					.header("X-Roles", rolesHeader)
					.build();
			return chain.filter(exchange.mutate().request(mutated).build());
		} catch (Exception e) {
			return reject(exchange, HttpStatus.UNAUTHORIZED);
		}
	}

	private boolean isPublic(String path) {
		for (String prefix : PUBLIC_PREFIXES) {
			if (path.startsWith(prefix)) {
				return true;
			}
		}
		return false;
	}

	private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status) {
		exchange.getResponse().setStatusCode(status);
		return exchange.getResponse().setComplete();
	}
}
