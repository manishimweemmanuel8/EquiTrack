package rw.equitrack.auth.security;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

@Component
public class KeycloakIdTokenVerifier {

	private final JwtDecoder decoder;
	private final String expectedIssuer;
	private final String expectedAudience;

	public KeycloakIdTokenVerifier(OidcProperties props) {
		this.decoder = NimbusJwtDecoder.withJwkSetUri(props.jwksUri()).build();
		this.expectedIssuer = props.issuerUri();
		this.expectedAudience = props.clientId();
	}

	public Jwt verify(String idToken) {
		Jwt jwt = decoder.decode(idToken);
		if (!expectedIssuer.equals(jwt.getIssuer() == null ? null : jwt.getIssuer().toString())) {
			throw new IllegalArgumentException("ID token issuer mismatch");
		}
		if (jwt.getAudience() == null || !jwt.getAudience().contains(expectedAudience)) {
			throw new IllegalArgumentException("ID token audience mismatch");
		}
		return jwt;
	}
}
