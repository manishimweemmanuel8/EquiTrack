package rw.equitrack.organization.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.equitrack.shared.domain.TenantAwareEntity;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "org_tier", schema = "organization")
public class OrgTier extends TenantAwareEntity {

	@Column(nullable = false)
	private Short depth;

	@Column(nullable = false, length = 64)
	private String code;

	@Column(nullable = false)
	private String label;

	@Column(name = "allow_skip", nullable = false)
	private boolean allowSkip = false;

	@Column(nullable = false, length = 32)
	private String kind = "GENERIC";
}
