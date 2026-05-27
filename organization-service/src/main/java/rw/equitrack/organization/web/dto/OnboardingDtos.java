package rw.equitrack.organization.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class OnboardingDtos {

	public record TierSpec(
			@NotNull @Min(1) @Max(12) Short depth,
			@NotBlank @Size(max = 64) String code,
			@NotBlank @Size(max = 255) String label,
			boolean allowSkip) { }

	public record RootNodeSpec(
			@NotBlank @Size(max = 64) String tierCode,
			@NotBlank @Size(max = 64) String code,
			@NotBlank @Size(max = 255) String name) { }

	public record OnboardTenantRequest(
			@NotBlank @Size(max = 64) String code,
			@NotBlank @Size(max = 255) String displayName,
			@NotEmpty @Valid List<TierSpec> tiers,
			@NotNull @Valid RootNodeSpec rootNode) { }

	public record OnboardTenantResponse(
			UUID tenantId,
			String tenantCode,
			UUID rootNodeId,
			String rootNodePath,
			List<UUID> tierIds) { }

	private OnboardingDtos() { }
}
