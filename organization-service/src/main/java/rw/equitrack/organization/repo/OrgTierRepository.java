package rw.equitrack.organization.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.organization.domain.OrgTier;

import java.util.List;
import java.util.UUID;

public interface OrgTierRepository extends JpaRepository<OrgTier, UUID> {
	List<OrgTier> findByTenantIdOrderByDepthAsc(UUID tenantId);
}
