package rw.equitrack.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "role", schema = "auth")
public class Role extends TenantAwareEntity {

	@Column(nullable = false, length = 64)
	private String code;

	@Column(nullable = false)
	private String label;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private List<String> permissions = List.of();
}
