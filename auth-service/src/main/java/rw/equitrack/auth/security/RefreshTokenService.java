package rw.equitrack.auth.security;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.auth.domain.RefreshToken;
import rw.equitrack.auth.repo.RefreshTokenRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Issues opaque refresh tokens (32 bytes of CSPRNG, url-safe base64),
 * stores only their SHA-256 hash, and rotates on every use.
 */
@Service
public class RefreshTokenService {

	private final RefreshTokenRepository repo;
	private final JwtProperties props;
	private final SecureRandom random = new SecureRandom();

	public RefreshTokenService(RefreshTokenRepository repo, JwtProperties props) {
		this.repo = repo;
		this.props = props;
	}

	public record Issued(String rawToken, RefreshToken record) { }

	@Transactional
	public Issued issue(UUID userId) {
		byte[] buf = new byte[32];
		random.nextBytes(buf);
		String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
		Instant now = Instant.now();
		RefreshToken rt = new RefreshToken();
		rt.setId(UUID.randomUUID());
		rt.setUserId(userId);
		rt.setTokenHash(hash(raw));
		rt.setIssuedAt(now);
		rt.setExpiresAt(now.plus(props.refreshTtlDays(), ChronoUnit.DAYS));
		repo.save(rt);
		return new Issued(raw, rt);
	}

	@Transactional
	public RefreshToken consume(String rawToken) {
		RefreshToken rt = repo.findByTokenHash(hash(rawToken))
				.orElseThrow(() -> new IllegalArgumentException("Unknown refresh token"));
		Instant now = Instant.now();
		if (rt.getRevokedAt() != null) {
			throw new IllegalArgumentException("Refresh token revoked");
		}
		if (rt.getExpiresAt().isBefore(now)) {
			throw new IllegalArgumentException("Refresh token expired");
		}
		rt.setRevokedAt(now);
		return rt;
	}

	@Transactional
	public void revoke(String rawToken) {
		repo.findByTokenHash(hash(rawToken)).ifPresent(rt -> {
			if (rt.getRevokedAt() == null) {
				rt.setRevokedAt(Instant.now());
			}
		});
	}

	@Transactional
	public void revokeAllForUser(UUID userId) {
		repo.revokeAllForUser(userId, Instant.now());
	}

	static String hash(String raw) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-256 unavailable", e);
		}
	}
}
