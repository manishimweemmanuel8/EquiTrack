package rw.equitrack.shared.tenant;

import java.util.UUID;

/**
 * Thread-local current tenant. Populated by a gateway-injected JWT claim
 * at the start of every request, cleared at the end. Repositories enable
 * Hibernate's tenantFilter with this value.
 */
public final class TenantContext {

	private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

	private TenantContext() {}

	public static void set(UUID tenantId) {
		CURRENT.set(tenantId);
	}

	public static UUID get() {
		UUID id = CURRENT.get();
		if (id == null) {
			throw new IllegalStateException("Tenant not set on current thread");
		}
		return id;
	}

	public static UUID getOrNull() {
		return CURRENT.get();
	}

	public static void clear() {
		CURRENT.remove();
	}
}
