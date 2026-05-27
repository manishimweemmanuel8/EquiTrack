package rw.equitrack.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "equitrack.jwt")
public record JwtProperties(
		String issuer,
		String secret,
		int ttlMinutes,
		int refreshTtlDays) {

	public JwtProperties {
		if (ttlMinutes <= 0) {
			ttlMinutes = 15;
		}
		if (refreshTtlDays <= 0) {
			refreshTtlDays = 30;
		}
	}
}
