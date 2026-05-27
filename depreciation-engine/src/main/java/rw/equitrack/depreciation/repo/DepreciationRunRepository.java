package rw.equitrack.depreciation.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rw.equitrack.depreciation.domain.DepreciationRun;

import java.util.UUID;

@Repository
public interface DepreciationRunRepository extends JpaRepository<DepreciationRun, UUID> {
	Page<DepreciationRun> findByTenantIdOrderByCreatedAtDesc(UUID tenantId, Pageable pageable);
}
