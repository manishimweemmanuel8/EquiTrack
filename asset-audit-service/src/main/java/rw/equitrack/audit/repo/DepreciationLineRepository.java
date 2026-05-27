package rw.equitrack.audit.repo;

import org.springframework.data.mongodb.repository.MongoRepository;
import rw.equitrack.audit.domain.DepreciationLineDoc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DepreciationLineRepository extends MongoRepository<DepreciationLineDoc, String> {
	List<DepreciationLineDoc> findByTenantIdAndPeriodOrderByOrgNodeIdAscAssetIdAsc(UUID tenantId, LocalDate period);
}
