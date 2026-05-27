package rw.equitrack.organization.security;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Arrays;
import java.util.List;

/**
 * Reads the X-Roles header set by the gateway after JWT validation. Used by
 * cross-tenant endpoints (e.g. tenant onboarding) to assert the caller carries
 * the SYS_ADMIN role since organization-service does not pull in Spring Security.
 */
public final class PlatformRoleContext {

	public static final String SYS_ADMIN = "SYS_ADMIN";

	public static List<String> rolesOf(HttpServletRequest request) {
		String header = request.getHeader("X-Roles");
		if (header == null || header.isBlank()) {
			return List.of();
		}
		return Arrays.stream(header.split(","))
				.map(String::trim)
				.filter(s -> !s.isEmpty())
				.toList();
	}

	public static boolean isSysAdmin(HttpServletRequest request) {
		return rolesOf(request).contains(SYS_ADMIN);
	}

	private PlatformRoleContext() { }
}
