package rw.equitrack.depreciation.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import rw.equitrack.shared.tenant.TenantContext;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(10)
public class TenantContextFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(HttpServletRequest request,
	                                HttpServletResponse response,
	                                FilterChain chain) throws ServletException, IOException {
		String header = request.getHeader("X-Tenant-Id");
		boolean set = false;
		try {
			if (header != null && !header.isBlank()) {
				TenantContext.set(UUID.fromString(header.trim()));
				set = true;
			}
			chain.doFilter(request, response);
		} finally {
			if (set) TenantContext.clear();
		}
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return path.startsWith("/actuator");
	}
}
