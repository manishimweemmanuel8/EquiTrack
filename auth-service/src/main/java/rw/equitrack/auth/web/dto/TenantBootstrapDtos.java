package rw.equitrack.auth.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class TenantBootstrapDtos {

	public record BootstrapTenantRequest(
			@NotNull UUID tenantId,
			@NotBlank String rootNodePath,
			@NotBlank @Email String adminEmail,
			@NotBlank @Size(min = 8, max = 100) String adminPassword,
			@NotBlank String adminDisplayName) { }

	public record BootstrapTenantResponse(
			UUID tenantId,
			UUID adminUserId,
			UUID tenantAdminRoleId,
			String adminEmail) { }

	private TenantBootstrapDtos() { }
}
