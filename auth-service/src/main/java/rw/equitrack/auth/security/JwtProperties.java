package rw.equitrack.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "equitrack.jwt")
public record JwtProperties(
		String issuer,
		int ttlMinutes,
		int refreshTtlDays,
		String privateKeyPem,
		String publicKeyPem,
		String keyId) {

	public JwtProperties {
		if (ttlMinutes <= 0) {
			ttlMinutes = 15;
		}
		if (refreshTtlDays <= 0) {
			refreshTtlDays = 30;
		}
	}
}
