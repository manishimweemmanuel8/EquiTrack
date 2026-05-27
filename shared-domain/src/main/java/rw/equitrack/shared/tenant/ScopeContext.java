package rw.equitrack.shared.tenant;

import java.util.List;

/**
 * Thread-local cascading-RBAC scope (ADR-014). Populated alongside
 * {@link TenantContext} from the gateway-set X-Scope-Roots header
 * (a comma-separated list of ltree paths the user is granted).
 */
public final class ScopeContext {

	private static final ThreadLocal<List<String>> CURRENT = new ThreadLocal<>();

	private ScopeContext() { }

	public static void set(List<String> scopeRoots) {
		CURRENT.set(scopeRoots == null ? List.of() : List.copyOf(scopeRoots));
	}

	public static List<String> get() {
		List<String> v = CURRENT.get();
		return v == null ? List.of() : v;
	}

	public static void clear() {
		CURRENT.remove();
	}

	/**
	 * ADR-014: a grant on ltree path P covers any resource whose path is P
	 * or a strict descendant of P. Empty scopes deny every path.
	 */
	public static boolean covers(String resourcePath) {
		if (resourcePath == null || resourcePath.isBlank()) {
			return false;
		}
		for (String root : get()) {
			if (resourcePath.equals(root) || resourcePath.startsWith(root + ".")) {
				return true;
			}
		}
		return false;
	}
}
