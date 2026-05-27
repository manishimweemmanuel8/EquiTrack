package rw.equitrack.organization.domain;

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
@Table(name = "org_node_member", schema = "organization")
public class OrgNodeMember {

	@Id
	@Column(nullable = false)
	private UUID id;

	@Column(name = "tenant_id", nullable = false)
	private UUID tenantId;

	@Column(name = "node_id", nullable = false)
	private UUID nodeId;

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Column(name = "role_id")
	private UUID roleId;

	@Column(name = "assigned_at", nullable = false)
	private Instant assignedAt = Instant.now();

	@Column(name = "assigned_by")
	private UUID assignedBy;
}
