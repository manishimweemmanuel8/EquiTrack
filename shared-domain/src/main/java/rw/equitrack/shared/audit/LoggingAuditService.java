package rw.equitrack.shared.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingAuditService implements AuditService {

	private static final Logger log = LoggerFactory.getLogger(LoggingAuditService.class);

	@Override
	public void record(AuditEvent event) {
		log.info("AUDIT tenant={} actor={} action={} target={}:{} ip={} payload={}",
				event.tenantId(),
				event.actorUserId(),
				event.action(),
				event.targetType(),
				event.targetId(),
				event.ip(),
				event.payload());
	}
}
