package rw.equitrack.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import java.util.UUID;

/**
 * Superclass for any entity that is per-tenant.
 * Services activate the filter at the start of each request from the JWT's tenant claim
 * via TenantContext; the filter rejects cross-tenant reads at the SQL layer.
 */
@Getter
@Setter
@MappedSuperclass
@FilterDef(name = "tenantFilter", parameters = @ParamDef(name = "tenantId", type = UUID.class))
@Filter(name = "tenantFilter", condition = "tenant_id = :tenantId")
public abstract class TenantAwareEntity extends BaseEntity {

	@Column(name = "tenant_id", nullable = false, updatable = false)
	private UUID tenantId;
}
