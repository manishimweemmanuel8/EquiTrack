package rw.equitrack.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.domain.RefreshToken;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.security.AppUserDetailsService;
import rw.equitrack.auth.security.EquiTrackJwtIssuer;
import rw.equitrack.auth.security.JwtProperties;
import rw.equitrack.auth.security.RefreshTokenService;
import rw.equitrack.auth.web.dto.AuthDtos.LoginRequest;
import rw.equitrack.auth.web.dto.AuthDtos.LogoutRequest;
import rw.equitrack.auth.web.dto.AuthDtos.MeResponse;
import rw.equitrack.auth.web.dto.AuthDtos.RefreshRequest;
import rw.equitrack.auth.web.dto.AuthDtos.TokenRequest;
import rw.equitrack.auth.web.dto.AuthDtos.TokenResponse;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Paths here are auth-service-local — the gateway strips its /api/auth prefix
 * before forwarding (see RouteConfig in gateway-service). Externally these
 * endpoints are reached at /api/auth/login, /api/auth/refresh, etc.
 */
@RestController
public class AuthController {

	private static final int MAX_FAILED_ATTEMPTS = 5;
	private static final int LOCKOUT_MINUTES = 15;

	private final AuthenticationManager authManager;
	private final AppUserRepository users;
	private final AppUserDetailsService details;
	private final EquiTrackJwtIssuer issuer;
	private final RefreshTokenService refreshTokens;
	private final JwtProperties props;

	public AuthController(AuthenticationManager authManager,
	                      AppUserRepository users,
	                      AppUserDetailsService details,
	                      EquiTrackJwtIssuer issuer,
	                      RefreshTokenService refreshTokens,
	                      JwtProperties props) {
		this.authManager = authManager;
		this.users = users;
		this.details = details;
		this.issuer = issuer;
		this.refreshTokens = refreshTokens;
		this.props = props;
	}

	@PostMapping("/token")
	@Transactional
	public ResponseEntity<TokenResponse> token(@Valid @RequestBody TokenRequest req) {
		AppUser user = users.findByExternalSub(req.keycloakSub())
				.orElseGet(() -> {
					AppUser fresh = new AppUser();
					fresh.setTenantId(req.tenantId());
					fresh.setExternalSub(req.keycloakSub());
					fresh.setEmail(req.email());
					fresh.setDisplayName(req.displayName());
					return users.saveAndFlush(fresh);
				});
		if (!"ACTIVE".equals(user.getStatus())) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User inactive");
		}
		return ResponseEntity.ok(buildTokenResponse(user, null));
	}

	@PostMapping({"/login"})
	@Transactional
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest req) {
		AppUser user = users.findByEmailIgnoreCase(req.email()).orElse(null);
		if (user == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
		}
		if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.LOCKED, "Account locked");
		}
		try {
			Authentication auth = authManager.authenticate(
					new UsernamePasswordAuthenticationToken(req.email(), req.password()));
			user.setFailedLoginCount(0);
			user.setLockedUntil(null);
			users.save(user);
			return ResponseEntity.ok(buildTokenResponse(user, (org.springframework.security.core.userdetails.User) auth.getPrincipal()));
		} catch (BadCredentialsException e) {
			int next = user.getFailedLoginCount() + 1;
			user.setFailedLoginCount(next);
			if (next >= MAX_FAILED_ATTEMPTS) {
				user.setLockedUntil(Instant.now().plus(LOCKOUT_MINUTES, ChronoUnit.MINUTES));
				user.setFailedLoginCount(0);
			}
			users.save(user);
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
		} catch (AuthenticationException e) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication failed");
		}
	}

	@PostMapping("/refresh")
	@Transactional
	public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest req) {
		RefreshToken consumed;
		try {
			consumed = refreshTokens.consume(req.refreshToken());
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
		}
		AppUser user = users.findById(consumed.getUserId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
		if (!"ACTIVE".equals(user.getStatus())) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User inactive");
		}
		return ResponseEntity.ok(buildTokenResponse(user, null));
	}

	@PostMapping("/logout")
	@Transactional
	public ResponseEntity<Void> logout(@Valid @RequestBody LogoutRequest req) {
		refreshTokens.revoke(req.refreshToken());
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/me")
	public ResponseEntity<MeResponse> me(@AuthenticationPrincipal Jwt jwt) {
		if (jwt == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		UUID userId = UUID.fromString(jwt.getSubject());
		UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant_id"));
		String email = jwt.getClaimAsString("email");
		List<String> roles = jwt.getClaimAsStringList("roles");
		List<String> scopes = jwt.getClaimAsStringList("scope_roots");
		String displayName = users.findById(userId)
				.map(AppUser::getDisplayName)
				.orElse(email);
		return ResponseEntity.ok(new MeResponse(
				userId, tenantId, email, displayName,
				roles == null ? List.of() : roles,
				scopes == null ? List.of() : scopes));
	}

	private TokenResponse buildTokenResponse(AppUser user,
	                                         org.springframework.security.core.userdetails.User principal) {
		List<String> roles = details.roleCodesFor(user.getId());
		List<String> scopes = details.scopeRootsFor(user.getId());
		String access = issuer.issue(user.getId(), user.getTenantId(),
				user.getEmail(), roles, scopes);
		RefreshTokenService.Issued refresh = refreshTokens.issue(user.getId());
		MeResponse me = new MeResponse(user.getId(), user.getTenantId(), user.getEmail(),
				user.getDisplayName(), roles, scopes);
		return new TokenResponse(access, refresh.rawToken(), "Bearer",
				60L * props.ttlMinutes(), me);
	}
}
