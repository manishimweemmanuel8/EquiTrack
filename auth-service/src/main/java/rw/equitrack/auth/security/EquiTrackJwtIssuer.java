package rw.equitrack.auth.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Signs the internal EquiTrack JWT (HS256) consumed by every downstream
 * service through the gateway. ADR-014: must embed tenant_id + scope_roots
 * so policy checks can be made without re-querying auth-service.
 *
 * Keypair-based (RS256) signing replaces this once Vault PKI lands (Sprint 9+).
 */
@Component
public class EquiTrackJwtIssuer {

	private final JwtProperties props;
	private final byte[] secretBytes;

	public EquiTrackJwtIssuer(JwtProperties props) {
		this.props = props;
		this.secretBytes = props.secret().getBytes(StandardCharsets.UTF_8);
		if (secretBytes.length < 32) {
			throw new IllegalStateException("equitrack.jwt.secret must be >= 256 bits (32 chars) for HS256");
		}
	}

	public String issue(UUID userId, UUID tenantId, String email,
	                    List<String> roles, List<String> scopeRoots) {
		try {
			Instant now = Instant.now();
			Instant exp = now.plusSeconds(60L * props.ttlMinutes());
			JWTClaimsSet claims = new JWTClaimsSet.Builder()
					.issuer(props.issuer())
					.subject(userId.toString())
					.issueTime(Date.from(now))
					.expirationTime(Date.from(exp))
					.claim("tenant_id", tenantId.toString())
					.claim("email", email)
					.claim("roles", roles)
					.claim("scope_roots", scopeRoots)
					.build();
			SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
			jwt.sign(new MACSigner(secretBytes));
			return jwt.serialize();
		} catch (JOSEException e) {
			throw new IllegalStateException("Failed to sign EquiTrack JWT", e);
		}
	}

	public JWTClaimsSet verify(String token) {
		try {
			SignedJWT jwt = SignedJWT.parse(token);
			if (!jwt.verify(new MACVerifier(secretBytes))) {
				throw new IllegalArgumentException("Invalid signature");
			}
			JWTClaimsSet c = jwt.getJWTClaimsSet();
			if (c.getExpirationTime().toInstant().isBefore(Instant.now())) {
				throw new IllegalArgumentException("Token expired");
			}
			return c;
		} catch (ParseException | JOSEException e) {
			throw new IllegalArgumentException("Cannot verify token", e);
		}
	}
}
