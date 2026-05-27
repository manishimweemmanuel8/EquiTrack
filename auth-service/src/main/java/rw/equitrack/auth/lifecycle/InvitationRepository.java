package rw.equitrack.auth.lifecycle;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {
	Optional<Invitation> findByTokenHash(String tokenHash);

	List<Invitation> findByTenantIdOrderByIssuedAtDesc(UUID tenantId);
}
