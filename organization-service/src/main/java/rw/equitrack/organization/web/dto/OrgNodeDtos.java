package rw.equitrack.organization.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class OrgNodeDtos {

	public record CreateNodeRequest(
			UUID parentId,
			@NotNull UUID tierId,
			@NotBlank @Size(max = 64) String code,
			@NotBlank @Size(max = 255) String name) { }

	public record UpdateNodeRequest(
			@NotBlank @Size(max = 255) String name) { }

	public record MoveNodeRequest(@NotNull UUID newParentId) { }

	public record NodeResponse(UUID id, UUID parentId, UUID tierId, String code,
	                            String name, String path, Instant archivedAt) { }

	private OrgNodeDtos() { }
}
