package rw.equitrack.gateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Sets baseline security headers on every response. Values are conservative
 * defaults; relax per route via response-header rewriting if needed.
 */
@Component
public class SecurityHeadersFilter implements GlobalFilter, Ordered {

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		return chain.filter(exchange).then(Mono.fromRunnable(() -> {
			HttpHeaders h = exchange.getResponse().getHeaders();
			setIfAbsent(h,"Strict-Transport-Security", "max-age=31536000; includeSubDomains");
			setIfAbsent(h,"X-Content-Type-Options", "nosniff");
			setIfAbsent(h,"X-Frame-Options", "DENY");
			setIfAbsent(h,"Referrer-Policy", "strict-origin-when-cross-origin");
			setIfAbsent(h,"Content-Security-Policy",
					"default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; script-src 'self'");
		}));
	}

	private static void setIfAbsent(HttpHeaders h, String name, String value) {
		if (!h.containsKey(name)) {
			h.set(name, value);
		}
	}
}
