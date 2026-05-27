package rw.equitrack.auth.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.auth.domain.Role;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoleRepository extends JpaRepository<Role, UUID> {

	Optional<Role> findByTenantIdAndCode(UUID tenantId, String code);

	List<Role> findByTenantIdOrderByCodeAsc(UUID tenantId);
}
