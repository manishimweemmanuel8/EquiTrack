package rw.equitrack.organization.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class TenantDtos {

	public record CreateTenantRequest(
			@NotBlank @Size(max = 64) String code,
			@NotBlank @Size(max = 255) String displayName) { }

	public record TenantResponse(UUID id, String code, String displayName, String status) { }

	private TenantDtos() { }
}
