package rw.equitrack.gateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "equitrack.jwt")
public record JwtProperties(String jwksUri, int jwksCacheMinutes) {

	public JwtProperties {
		if (jwksCacheMinutes <= 0) {
			jwksCacheMinutes = 10;
		}
	}
}
