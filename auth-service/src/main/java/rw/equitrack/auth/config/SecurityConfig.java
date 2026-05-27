package rw.equitrack.auth.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import rw.equitrack.auth.security.JwtProperties;
import rw.equitrack.auth.security.OidcProperties;
import rw.equitrack.auth.security.RsaKeyManager;

import java.util.List;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, OidcProperties.class})
@EnableMethodSecurity
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder(10);
	}

	@Bean
	AuthenticationManager authenticationManager(UserDetailsService uds, PasswordEncoder encoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
		provider.setUserDetailsService(uds);
		provider.setPasswordEncoder(encoder);
		return new ProviderManager(provider);
	}

	@Bean
	JwtDecoder jwtDecoder(RsaKeyManager keys) throws java.security.NoSuchAlgorithmException,
			java.security.spec.InvalidKeySpecException, com.nimbusds.jose.JOSEException {
		return NimbusJwtDecoder.withPublicKey(keys.getJwk().toRSAPublicKey()).build();
	}

	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
		authorities.setAuthoritiesClaimName("roles");
		authorities.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
		converter.setJwtGrantedAuthoritiesConverter(jwt -> {
			List<String> roles = jwt.getClaimAsStringList("roles");
			if (roles == null) {
				return List.of();
			}
			return roles.stream()
					.map(r -> new SimpleGrantedAuthority("ROLE_" + r))
					.map(a -> (org.springframework.security.core.GrantedAuthority) a)
					.toList();
		});
		converter.setPrincipalClaimName("sub");
		return converter;
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http,
	                                        JwtAuthenticationConverter jwtConverter) throws Exception {
		http
				.csrf(AbstractHttpConfigurer::disable)
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(a -> a
						.requestMatchers(HttpMethod.POST, "/login", "/refresh", "/logout").permitAll()
						.requestMatchers("/oidc/**").permitAll()
						.requestMatchers(HttpMethod.POST,
								"/account/password/forgot",
								"/account/password/reset",
								"/account/email/verify/confirm",
								"/invitations/accept").permitAll()
						.requestMatchers("/actuator/**", "/.well-known/jwks.json").permitAll()
						.anyRequest().authenticated())
				.oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtConverter)));
		return http.build();
	}
}
