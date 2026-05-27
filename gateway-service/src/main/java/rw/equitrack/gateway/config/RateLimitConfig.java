package rw.equitrack.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Mono;

/**
 * Per-tenant rate-limiter key. The JwtValidationFilter sets X-Tenant-Id on every
 * authenticated request; unauthenticated public paths fall back to remote IP so
 * a single client cannot exhaust the limiter for everyone else.
 */
@Configuration
public class RateLimitConfig {

	@Bean("tenantKeyResolver")
	public KeyResolver tenantKeyResolver() {
		return exchange -> {
			String tenantId = exchange.getRequest().getHeaders().getFirst("X-Tenant-Id");
			if (tenantId != null && !tenantId.isBlank()) {
				return Mono.just("tenant:" + tenantId);
			}
			String ip = exchange.getRequest().getRemoteAddress() == null
					? "unknown"
					: exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
			return Mono.just("ip:" + ip);
		};
	}
}
