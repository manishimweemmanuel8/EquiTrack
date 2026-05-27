package rw.equitrack.auth.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.auth.domain.AppUser;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
	Optional<AppUser> findByEmailIgnoreCase(String email);

	Optional<AppUser> findByExternalSub(String externalSub);

	List<AppUser> findByTenantIdOrderByEmailAsc(UUID tenantId);
}
