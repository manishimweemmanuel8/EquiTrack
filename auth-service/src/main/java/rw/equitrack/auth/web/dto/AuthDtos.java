package rw.equitrack.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class AuthDtos {

	public record LoginRequest(
			@NotBlank @Email String email,
			@NotBlank String password) { }

	public record RefreshRequest(@NotBlank String refreshToken) { }

	public record LogoutRequest(@NotBlank String refreshToken) { }

	public record TokenResponse(
			String accessToken,
			String refreshToken,
			String tokenType,
			long expiresInSeconds,
			MeResponse user) {
		public String token() { return accessToken; }
	}

	public record TokenRequest(
			@NotBlank String keycloakSub,
			@NotBlank @Email String email,
			@NotBlank String displayName,
			@NotNull UUID tenantId) { }

	public record MeResponse(
			UUID userId,
			UUID tenantId,
			String email,
			String displayName,
			List<String> roles,
			List<String> scopeRoots) { }

	public record CreateUserRequest(
			@NotBlank @Email String email,
			@NotBlank @Size(min = 8, max = 100) String password,
			@NotBlank String displayName,
			@NotNull UUID tenantId) { }

	public record SetPasswordRequest(
			@NotBlank @Size(min = 8, max = 100) String password) { }

	public record UserResponse(UUID id, UUID tenantId, String email, String displayName, String status) { }

	public record CreateGrantRequest(
			@NotNull UUID roleId,
			@NotBlank String scopeRoot) { }

	public record GrantResponse(UUID id, UUID userId, UUID roleId, String scopeRoot) { }

	public record UserDetailResponse(
			UUID id,
			UUID tenantId,
			String email,
			String displayName,
			String status,
			boolean emailVerified,
			boolean mfaEnabled,
			List<GrantResponse> grants) { }

	private AuthDtos() { }
}
