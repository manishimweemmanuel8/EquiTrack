package rw.equitrack.audit.repo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import rw.equitrack.audit.domain.AuditEvent;

import java.util.UUID;

public interface AuditEventRepository extends MongoRepository<AuditEvent, String> {
	Page<AuditEvent> findByTenantIdAndAssetIdOrderByOccurredAtDesc(UUID tenantId, UUID assetId, Pageable pageable);
}
