package rw.equitrack.auth.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.auth.domain.UserRoleScope;

import java.util.List;
import java.util.UUID;

public interface UserRoleScopeRepository extends JpaRepository<UserRoleScope, UUID> {
	List<UserRoleScope> findByUserId(UUID userId);

	long countByRoleId(UUID roleId);
}
