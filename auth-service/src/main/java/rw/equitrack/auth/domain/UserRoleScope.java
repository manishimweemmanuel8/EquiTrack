package rw.equitrack.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnTransformer;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "user_role_scope", schema = "auth")
public class UserRoleScope extends TenantAwareEntity {

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Column(name = "role_id", nullable = false)
	private UUID roleId;

	@Column(name = "scope_root", nullable = false, columnDefinition = "ltree")
	@ColumnTransformer(read = "scope_root::text", write = "?::ltree")
	private String scopeRoot;
}
