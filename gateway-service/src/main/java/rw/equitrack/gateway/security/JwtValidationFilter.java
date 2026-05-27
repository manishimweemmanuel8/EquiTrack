package rw.equitrack.gateway.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URL;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Validates the EquiTrack JWT (RS256) on every request that isn't on the
 * public allowlist, extracts tenant_id, and rewrites the downstream request
 * to carry X-Tenant-Id. Public keys are pulled from auth-service's JWKS endpoint
 * with built-in TTL caching, so signing-key rotation requires no gateway restart.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtValidationFilter implements GlobalFilter, Ordered {

	private static final Set<String> PUBLIC_PREFIXES = Set.of(
			"/actuator",
			"/api/auth/login", "/api/auth/refresh",
			"/api/auth/oidc/",
			"/api/auth/account/password/forgot",
			"/api/auth/account/password/reset",
			"/api/auth/account/email/verify/confirm",
			"/api/auth/invitations/accept"
	);

	private final ConfigurableJWTProcessor<SecurityContext> processor;

	public JwtValidationFilter(JwtProperties props) throws Exception {
		long cacheMs = TimeUnit.MINUTES.toMillis(props.jwksCacheMinutes());
		JWKSource<SecurityContext> jwkSource = JWKSourceBuilder
				.create(new URL(props.jwksUri()))
				.cache(cacheMs, TimeUnit.SECONDS.toMillis(15))
				.retrying(true)
				.build();
		DefaultJWTProcessor<SecurityContext> p = new DefaultJWTProcessor<>();
		p.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, jwkSource));
		this.processor = p;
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
			JWTClaimsSet claims = processor.process(jwt, null);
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
