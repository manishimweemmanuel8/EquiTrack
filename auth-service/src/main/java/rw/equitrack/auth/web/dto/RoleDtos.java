package rw.equitrack.auth.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class RoleDtos {

	public record CreateRoleRequest(
			@NotBlank @Size(max = 64)
			@Pattern(regexp = "^[A-Z][A-Z0-9_]*$", message = "Role code must be UPPER_SNAKE_CASE")
			String code,
			@NotBlank @Size(max = 255) String label,
			@NotNull List<String> permissions) { }

	public record UpdateRoleRequest(
			@NotBlank @Size(max = 255) String label,
			@NotNull List<String> permissions) { }

	public record RoleResponse(
			UUID id,
			UUID tenantId,
			String code,
			String label,
			List<String> permissions,
			long grantCount) { }

	private RoleDtos() { }
}
