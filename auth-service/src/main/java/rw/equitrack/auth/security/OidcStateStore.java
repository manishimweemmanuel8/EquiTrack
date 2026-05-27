package rw.equitrack.auth.security;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory PKCE state store. Single-replica safe; for multi-replica deployments
 * this should be backed by Redis (planned in workstream A3 of the prod-readiness plan).
 */
@Component
public class OidcStateStore {

	public record Entry(String codeVerifier, String redirectAfter, Instant expiresAt) {}

	private final Map<String, Entry> entries = new ConcurrentHashMap<>();

	public void put(String state, String codeVerifier, String redirectAfter, int ttlSeconds) {
		evictExpired();
		entries.put(state, new Entry(codeVerifier, redirectAfter,
				Instant.now().plusSeconds(ttlSeconds)));
	}

	public Optional<Entry> consume(String state) {
		Entry e = entries.remove(state);
		if (e == null || e.expiresAt.isBefore(Instant.now())) {
			return Optional.empty();
		}
		return Optional.of(e);
	}

	private void evictExpired() {
		Instant now = Instant.now();
		entries.entrySet().removeIf(en -> en.getValue().expiresAt.isBefore(now));
	}
}
