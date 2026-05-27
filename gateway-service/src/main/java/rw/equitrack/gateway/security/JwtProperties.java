package rw.equitrack.gateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "equitrack.jwt")
public record JwtProperties(String secret) { }
