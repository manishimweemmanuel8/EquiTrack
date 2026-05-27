package rw.equitrack.organization.web.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public final class MemberDtos {

	public record AssignMemberRequest(
			@NotNull UUID userId,
			UUID roleId) { }

	public record MemberResponse(
			UUID id,
			UUID nodeId,
			UUID userId,
			UUID roleId,
			Instant assignedAt,
			UUID assignedBy) { }

	private MemberDtos() { }
}
