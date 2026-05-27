package rw.equitrack.auth.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.shared.audit.AuditEvent;
import rw.equitrack.shared.audit.AuditService;

import java.time.OffsetDateTime;

@Service
public class JpaAuditService implements AuditService {

	private static final Logger log = LoggerFactory.getLogger(JpaAuditService.class);

	private final AuditEventRepository repo;

	public JpaAuditService(AuditEventRepository repo) {
		this.repo = repo;
	}

	@Override
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void record(AuditEvent event) {
		try {
			AuditEventEntity e = new AuditEventEntity();
			e.setId(event.id());
			e.setTenantId(event.tenantId());
			e.setActorUserId(event.actorUserId());
			e.setAction(event.action());
			e.setTargetType(event.targetType());
			e.setTargetId(event.targetId());
			e.setPayload(event.payload());
			e.setIp(event.ip());
			e.setOccurredAt(event.occurredAt() == null ? OffsetDateTime.now() : event.occurredAt());
			repo.save(e);
		} catch (RuntimeException ex) {
			// Never let audit failures break the originating transaction.
			log.warn("Failed to persist audit event action={} target={}:{}: {}",
					event.action(), event.targetType(), event.targetId(), ex.toString());
		}
	}
}
