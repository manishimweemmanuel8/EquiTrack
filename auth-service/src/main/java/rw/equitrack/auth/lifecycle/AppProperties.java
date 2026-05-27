package rw.equitrack.auth.lifecycle;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "equitrack.app")
public record AppProperties(String baseUrl) {

	public String baseUrlOrDefault() {
		return baseUrl == null || baseUrl.isBlank() ? "http://localhost:4200" : baseUrl;
	}
}
