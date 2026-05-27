package rw.equitrack.auth.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.UUID;

public interface AuditEventRepository extends JpaRepository<AuditEventEntity, UUID> {

	@Query("""
		select e from AuditEventEntity e
		where (:tenantId is null or e.tenantId = :tenantId)
		  and (:actor    is null or e.actorUserId = :actor)
		  and (:action   is null or e.action = :action)
		  and (:from     is null or e.occurredAt >= :from)
		  and (:to       is null or e.occurredAt <  :to)
		order by e.occurredAt desc
		""")
	Page<AuditEventEntity> search(
			@Param("tenantId") UUID tenantId,
			@Param("actor") UUID actor,
			@Param("action") String action,
			@Param("from") OffsetDateTime from,
			@Param("to") OffsetDateTime to,
			Pageable pageable);
}
