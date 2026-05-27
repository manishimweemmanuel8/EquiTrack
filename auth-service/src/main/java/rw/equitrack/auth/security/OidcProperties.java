package rw.equitrack.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "equitrack.oidc")
public record OidcProperties(
		String issuerUri,
		String clientId,
		String clientSecret,
		String redirectUri,
		String postLoginUri,
		int stateTtlSeconds
) {
	public OidcProperties {
		if (stateTtlSeconds <= 0) {
			stateTtlSeconds = 300;
		}
	}

	public String authorizationEndpoint() {
		return issuerUri + "/protocol/openid-connect/auth";
	}

	public String tokenEndpoint() {
		return issuerUri + "/protocol/openid-connect/token";
	}

	public String jwksUri() {
		return issuerUri + "/protocol/openid-connect/certs";
	}
}
