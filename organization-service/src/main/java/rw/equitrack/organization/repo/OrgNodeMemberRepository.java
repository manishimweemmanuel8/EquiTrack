package rw.equitrack.organization.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.equitrack.organization.domain.OrgNodeMember;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrgNodeMemberRepository extends JpaRepository<OrgNodeMember, UUID> {

	List<OrgNodeMember> findByNodeIdOrderByAssignedAtAsc(UUID nodeId);

	Optional<OrgNodeMember> findByNodeIdAndUserId(UUID nodeId, UUID userId);

	long countByNodeId(UUID nodeId);
}
