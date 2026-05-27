package rw.equitrack.auth.web;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.security.AppUserDetailsService;
import rw.equitrack.auth.security.EquiTrackJwtIssuer;
import rw.equitrack.auth.security.JwtProperties;
import rw.equitrack.auth.security.KeycloakIdTokenVerifier;
import rw.equitrack.auth.security.OidcProperties;
import rw.equitrack.auth.security.OidcStateStore;
import rw.equitrack.auth.security.RefreshTokenService;
import rw.equitrack.auth.web.dto.AuthDtos.MeResponse;
import rw.equitrack.auth.web.dto.AuthDtos.TokenResponse;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * OAuth 2.0 Authorization-Code flow with PKCE (S256) against Keycloak.
 * Replaces the dev /token endpoint that trusted a client-supplied Keycloak sub.
 *
 * Externally reached via gateway at /api/auth/oidc/authorize and /api/auth/oidc/callback.
 */
@RestController
@RequestMapping("/oidc")
public class OidcAuthController {

	private static final SecureRandom RANDOM = new SecureRandom();

	private final OidcProperties props;
	private final OidcStateStore stateStore;
	private final KeycloakIdTokenVerifier idTokenVerifier;
	private final AppUserRepository users;
	private final AppUserDetailsService details;
	private final EquiTrackJwtIssuer issuer;
	private final RefreshTokenService refreshTokens;
	private final JwtProperties jwtProps;
	private final RestClient http = RestClient.create();

	public OidcAuthController(OidcProperties props,
	                          OidcStateStore stateStore,
	                          KeycloakIdTokenVerifier idTokenVerifier,
	                          AppUserRepository users,
	                          AppUserDetailsService details,
	                          EquiTrackJwtIssuer issuer,
	                          RefreshTokenService refreshTokens,
	                          JwtProperties jwtProps) {
		this.props = props;
		this.stateStore = stateStore;
		this.idTokenVerifier = idTokenVerifier;
		this.users = users;
		this.details = details;
		this.issuer = issuer;
		this.refreshTokens = refreshTokens;
		this.jwtProps = jwtProps;
	}

	@GetMapping("/authorize")
	public ResponseEntity<Void> authorize(@RequestParam(required = false) String redirectAfter) {
		String state = randomUrlSafe(32);
		String codeVerifier = randomUrlSafe(48);
		String codeChallenge = s256(codeVerifier);
		stateStore.put(state, codeVerifier, redirectAfter == null ? "/" : redirectAfter,
				props.stateTtlSeconds());

		URI location = UriComponentsBuilder.fromUriString(props.authorizationEndpoint())
				.queryParam("response_type", "code")
				.queryParam("client_id", props.clientId())
				.queryParam("redirect_uri", props.redirectUri())
				.queryParam("scope", "openid profile email")
				.queryParam("state", state)
				.queryParam("code_challenge", codeChallenge)
				.queryParam("code_challenge_method", "S256")
				.encode()
				.build()
				.toUri();
		return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
	}

	public record CallbackRequest(String code, String state) {}

	@PostMapping("/callback")
	@Transactional
	public ResponseEntity<TokenResponse> callback(@RequestBody CallbackRequest req) {
		if (req == null || req.code() == null || req.state() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing code or state");
		}
		OidcStateStore.Entry entry = stateStore.consume(req.state())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired state"));

		Map<String, Object> tokenResponse;
		try {
			tokenResponse = exchangeCode(req.code(), entry.codeVerifier());
		} catch (Exception e) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token exchange failed: " + e.getMessage());
		}

		String idToken = (String) tokenResponse.get("id_token");
		if (idToken == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No id_token in response");
		}
		Jwt verified;
		try {
			verified = idTokenVerifier.verify(idToken);
		} catch (RuntimeException e) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ID token invalid: " + e.getMessage());
		}

		String sub = verified.getSubject();
		String email = verified.getClaimAsString("email");
		String displayName = firstNonBlank(
				verified.getClaimAsString("name"),
				verified.getClaimAsString("preferred_username"),
				email);
		String tenantIdClaim = verified.getClaimAsString("tenant_id");
		if (tenantIdClaim == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"ID token missing tenant_id claim (Keycloak protocol-mapper required)");
		}
		UUID tenantId;
		try {
			tenantId = UUID.fromString(tenantIdClaim);
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "tenant_id claim is not a UUID");
		}

		AppUser user = users.findByExternalSub(sub).orElseGet(() -> {
			AppUser fresh = new AppUser();
			fresh.setTenantId(tenantId);
			fresh.setExternalSub(sub);
			fresh.setEmail(email);
			fresh.setDisplayName(displayName);
			return users.saveAndFlush(fresh);
		});
		if (!"ACTIVE".equals(user.getStatus())) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User inactive");
		}

		List<String> roles = details.roleCodesFor(user.getId());
		List<String> scopes = details.scopeRootsFor(user.getId());
		String access = issuer.issue(user.getId(), user.getTenantId(),
				user.getEmail(), roles, scopes);
		RefreshTokenService.Issued refresh = refreshTokens.issue(user.getId());
		MeResponse me = new MeResponse(user.getId(), user.getTenantId(), user.getEmail(),
				user.getDisplayName(), roles, scopes);
		return ResponseEntity.ok(new TokenResponse(access, refresh.rawToken(), "Bearer",
				60L * jwtProps.ttlMinutes(), me));
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> exchangeCode(String code, String codeVerifier) {
		String body = "grant_type=authorization_code"
				+ "&code=" + urlEncode(code)
				+ "&redirect_uri=" + urlEncode(props.redirectUri())
				+ "&client_id=" + urlEncode(props.clientId())
				+ "&code_verifier=" + urlEncode(codeVerifier);
		if (props.clientSecret() != null && !props.clientSecret().isBlank()) {
			body += "&client_secret=" + urlEncode(props.clientSecret());
		}
		return http.post()
				.uri(props.tokenEndpoint())
				.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE)
				.body(body)
				.retrieve()
				.body(Map.class);
	}

	private static String randomUrlSafe(int bytes) {
		byte[] buf = new byte[bytes];
		RANDOM.nextBytes(buf);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
	}

	private static String s256(String verifier) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(verifier.getBytes(StandardCharsets.US_ASCII));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static String urlEncode(String s) {
		return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	private static String firstNonBlank(String... values) {
		for (String v : values) {
			if (v != null && !v.isBlank()) return v;
		}
		return null;
	}
}
