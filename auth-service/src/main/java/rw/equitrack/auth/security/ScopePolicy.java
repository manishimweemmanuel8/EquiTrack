package rw.equitrack.auth.security;

import java.util.List;

/**
 * ADR-014 cascading-RBAC check: a user's grant on ltree path P covers any
 * resource whose path is P or a descendant of P. Pure-function: no DB access.
 */
public final class ScopePolicy {

	private ScopePolicy() { }

	public static boolean covers(List<String> scopeRoots, String resourcePath) {
		if (resourcePath == null || resourcePath.isBlank()) {
			return false;
		}
		for (String root : scopeRoots) {
			if (resourcePath.equals(root) || resourcePath.startsWith(root + ".")) {
				return true;
			}
		}
		return false;
	}
}
