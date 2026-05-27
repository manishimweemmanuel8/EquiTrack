package rw.equitrack.assetcore.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import rw.equitrack.shared.tenant.ScopeContext;
import rw.equitrack.shared.tenant.TenantContext;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
@Order(10)
public class TenantContextFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(HttpServletRequest request,
	                                HttpServletResponse response,
	                                FilterChain chain) throws ServletException, IOException {
		String tenantHeader = request.getHeader("X-Tenant-Id");
		String scopeHeader = request.getHeader("X-Scope-Roots");
		boolean set = false;
		try {
			if (tenantHeader != null && !tenantHeader.isBlank()) {
				TenantContext.set(UUID.fromString(tenantHeader.trim()));
				List<String> scopes = scopeHeader == null || scopeHeader.isBlank()
						? List.of()
						: Arrays.stream(scopeHeader.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
				ScopeContext.set(scopes);
				set = true;
			}
			chain.doFilter(request, response);
		} finally {
			if (set) {
				TenantContext.clear();
				ScopeContext.clear();
			}
		}
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return path.startsWith("/actuator") || path.startsWith("/v3/api-docs") || path.startsWith("/swagger-ui");
	}
}
