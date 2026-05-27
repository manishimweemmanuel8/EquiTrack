package rw.equitrack.organization.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public final class OrgTierDtos {

	public static final String KIND_PATTERN = "^(GENERIC|DEPARTMENT|LOCATION|BRANCH)$";

	public record CreateTierRequest(
			@NotNull @Min(1) @Max(12) Short depth,
			@NotBlank @Size(max = 64) String code,
			@NotBlank @Size(max = 255) String label,
			boolean allowSkip,
			@Pattern(regexp = KIND_PATTERN, message = "kind must be GENERIC|DEPARTMENT|LOCATION|BRANCH")
			String kind) { }

	public record UpdateTierRequest(
			@NotBlank @Size(max = 255) String label,
			boolean allowSkip,
			@Pattern(regexp = KIND_PATTERN) String kind) { }

	public record TierResponse(UUID id, Short depth, String code, String label, boolean allowSkip, String kind) { }

	private OrgTierDtos() { }
}
