package rw.equitrack.auth.lifecycle;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "invitation", schema = "auth")
public class Invitation {

	@Id
	@Column(nullable = false)
	private UUID id;

	@Column(name = "tenant_id", nullable = false)
	private UUID tenantId;

	@Column(nullable = false, length = 320)
	private String email;

	@Column(name = "display_name", nullable = false)
	private String displayName;

	@Column(name = "role_id", nullable = false)
	private UUID roleId;

	@Column(name = "scope_root", nullable = false, columnDefinition = "ltree")
	private String scopeRoot;

	@Column(name = "token_hash", nullable = false, unique = true, length = 64)
	private String tokenHash;

	@Column(name = "invited_by")
	private UUID invitedBy;

	@Column(name = "issued_at", nullable = false)
	private Instant issuedAt;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "accepted_at")
	private Instant acceptedAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "accepted_user_id")
	private UUID acceptedUserId;

	public Status status() {
		if (acceptedAt != null) return Status.ACCEPTED;
		if (revokedAt != null) return Status.REVOKED;
		if (expiresAt.isBefore(Instant.now())) return Status.EXPIRED;
		return Status.PENDING;
	}

	public enum Status { PENDING, ACCEPTED, REVOKED, EXPIRED }
}
