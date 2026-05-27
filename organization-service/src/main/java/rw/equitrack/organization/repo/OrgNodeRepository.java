package rw.equitrack.organization.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.equitrack.organization.domain.OrgNode;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrgNodeRepository extends JpaRepository<OrgNode, UUID> {

	@Query(value = "SELECT * FROM organization.org_node WHERE path <@ cast(:root AS ltree)",
			nativeQuery = true)
	List<OrgNode> findDescendantsOf(@Param("root") String root);

	Optional<OrgNode> findByTenantIdAndPath(UUID tenantId, String path);

	long countByParentId(UUID parentId);

	long countByTierId(UUID tierId);

	/**
	 * Atomic subtree re-parenting per ADR-012. Rewrites every descendant's ltree path
	 * in a single UPDATE — caller must wrap in a transaction.
	 */
	@Modifying
	@Query(value = """
			UPDATE organization.org_node
			   SET path = (:newPrefix || substring(path::text from char_length(:oldPrefix) + 1))::ltree
			 WHERE path <@ cast(:oldPrefix AS ltree)
			""", nativeQuery = true)
	int rewriteSubtreePaths(@Param("oldPrefix") String oldPrefix,
	                        @Param("newPrefix") String newPrefix);
}
