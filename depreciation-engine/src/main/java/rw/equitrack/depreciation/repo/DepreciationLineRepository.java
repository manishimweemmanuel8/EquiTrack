package rw.equitrack.depreciation.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rw.equitrack.depreciation.domain.DepreciationLine;

import java.util.List;
import java.util.UUID;

@Repository
public interface DepreciationLineRepository extends JpaRepository<DepreciationLine, UUID> {
	Page<DepreciationLine> findByRunIdOrderByAssetId(UUID runId, Pageable pageable);
	List<DepreciationLine> findByRunIdOrderByAssetId(UUID runId);
	Page<DepreciationLine> findByRunIdAndAssetIdOrderByAssetId(UUID runId, UUID assetId, Pageable pageable);
}
