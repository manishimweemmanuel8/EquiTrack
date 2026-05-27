package rw.equitrack.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class AccountDtos {

	public record ForgotPasswordRequest(@NotBlank @Email String email) { }

	public record ResetPasswordRequest(
			@NotBlank String token,
			@NotBlank @Size(min = 8, max = 100) String newPassword) { }

	public record ChangePasswordRequest(
			@NotBlank String currentPassword,
			@NotBlank @Size(min = 8, max = 100) String newPassword) { }

	public record VerifyEmailRequestRequest(@NotBlank @Email String email) { }

	public record VerifyEmailConfirmRequest(@NotBlank String token) { }

	public record CreateInvitationRequest(
			@NotBlank @Email String email,
			@NotBlank String displayName,
			@NotNull UUID roleId,
			@NotBlank String scopeRoot) { }

	public record InvitationResponse(
			UUID id,
			UUID tenantId,
			String email,
			String displayName,
			UUID roleId,
			String scopeRoot,
			String status,
			String issuedAt,
			String expiresAt,
			String acceptUrl) { }

	public record AcceptInvitationRequest(
			@NotBlank String token,
			@NotBlank @Size(min = 8, max = 100) String password) { }

	private AccountDtos() { }
}
