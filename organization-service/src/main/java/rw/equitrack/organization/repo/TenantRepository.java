package rw.equitrack.organization.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.organization.domain.Tenant;

import java.util.Optional;
import java.util.UUID;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {
	Optional<Tenant> findByCode(String code);
}
