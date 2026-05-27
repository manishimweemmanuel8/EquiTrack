package rw.equitrack.auth.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Signs the internal EquiTrack JWT (RS256) consumed by every downstream
 * service through the gateway. ADR-014: must embed tenant_id + scope_roots
 * so policy checks can be made without re-querying auth-service.
 * Public key material is published at /.well-known/jwks.json.
 */
@Component
public class EquiTrackJwtIssuer {

	private final JwtProperties props;
	private final RsaKeyManager keys;

	public EquiTrackJwtIssuer(JwtProperties props, RsaKeyManager keys) {
		this.props = props;
		this.keys = keys;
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
			JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
					.keyID(keys.getJwk().getKeyID())
					.build();
			SignedJWT jwt = new SignedJWT(header, claims);
			jwt.sign(new RSASSASigner(keys.getJwk()));
			return jwt.serialize();
		} catch (JOSEException e) {
			throw new IllegalStateException("Failed to sign EquiTrack JWT", e);
		}
	}

	public JWTClaimsSet verify(String token) {
		try {
			SignedJWT jwt = SignedJWT.parse(token);
			if (!jwt.verify(new RSASSAVerifier(keys.getJwk().toRSAPublicKey()))) {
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
