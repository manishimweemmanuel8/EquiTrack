package rw.equitrack.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.vault.core.VaultTemplate;
import org.springframework.vault.support.VaultResponse;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Fetches short-lived MinIO credentials from Vault's AWS secrets engine and
 * refreshes them before lease expiry. Activated when {@code minio.vault-enabled=true}.
 */
public class VaultMinioCredentialsProvider {

	private static final Logger log = LoggerFactory.getLogger(VaultMinioCredentialsProvider.class);

	private final VaultTemplate vault;
	private final String credentialPath;
	private final AtomicReference<Credentials> current = new AtomicReference<>();

	public VaultMinioCredentialsProvider(VaultTemplate vault, String credentialPath) {
		this.vault = vault;
		this.credentialPath = credentialPath;
		refresh();
	}

	public Credentials current() {
		Credentials c = current.get();
		if (c == null) throw new IllegalStateException("MinIO credentials not initialised");
		return c;
	}

	@Scheduled(fixedDelayString = "${minio.vault.refresh-check-ms:60000}")
	public void maybeRefresh() {
		Credentials c = current.get();
		if (c == null || Instant.now().isAfter(c.refreshAt())) {
			refresh();
		}
	}

	private synchronized void refresh() {
		VaultResponse resp = vault.read(credentialPath);
		if (resp == null || resp.getData() == null) {
			throw new IllegalStateException("Vault returned no data for " + credentialPath);
		}
		Map<String, Object> data = resp.getData();
		String access = (String) data.get("access_key");
		String secret = (String) data.get("secret_key");
		Long lease = resp.getLeaseDuration();
		long ttl = lease == null || lease <= 0 ? 3600L : lease;
		Instant refreshAt = Instant.now().plusSeconds((long) (ttl * 0.7));
		current.set(new Credentials(access, secret, refreshAt));
		log.info("Issued MinIO creds from Vault, lease={}s, refresh in ~{}s", ttl, (long) (ttl * 0.7));
	}

	public record Credentials(String accessKey, String secretKey, Instant refreshAt) {}
}
