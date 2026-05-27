package rw.equitrack.organization.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.equitrack.shared.domain.BaseEntity;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "tenant", schema = "organization")
public class Tenant extends BaseEntity {

	@Column(nullable = false, unique = true, length = 64)
	private String code;

	@Column(name = "display_name", nullable = false)
	private String displayName;

	@Column(nullable = false, length = 32)
	private String status = "ACTIVE";
}
