package rw.equitrack.shared.audit;

public interface AuditService {

	void record(AuditEvent event);
}
