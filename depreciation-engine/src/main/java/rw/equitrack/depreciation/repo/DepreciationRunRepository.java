package rw.equitrack.depreciation.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rw.equitrack.depreciation.domain.DepreciationRun;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DepreciationRunRepository extends JpaRepository<DepreciationRun, UUID> {
	Page<DepreciationRun> findByTenantIdOrderByCreatedAtDesc(UUID tenantId, Pageable pageable);

	Optional<DepreciationRun> findFirstByTenantIdAndOrgNodeIdAndPeriod(
			UUID tenantId, UUID orgNodeId, LocalDate period);
}
