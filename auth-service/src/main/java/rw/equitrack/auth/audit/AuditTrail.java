package rw.equitrack.auth.audit;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rw.equitrack.shared.audit.AuditEvent;
import rw.equitrack.shared.audit.AuditService;

import java.util.Map;
import java.util.UUID;

/**
 * Convenience wrapper that snapshots actor + tenant + client IP from the
 * current request and records an audit event. Use from controllers/services
 * for any mutating admin action.
 */
@Component
public class AuditTrail {

	private final AuditService audit;

	public AuditTrail(AuditService audit) {
		this.audit = audit;
	}

	public void record(String action, String targetType, String targetId, Map<String, Object> payload) {
		Jwt jwt = currentJwt();
		UUID tenantId = jwt == null ? null : safeUuid(jwt.getClaimAsString("tenant_id"));
		UUID actor = jwt == null ? null : safeUuid(jwt.getSubject());
		audit.record(AuditEvent.builder()
				.tenantId(tenantId)
				.actorUserId(actor)
				.action(action)
				.targetType(targetType)
				.targetId(targetId)
				.payload(payload)
				.ip(clientIp())
				.build());
	}

	public void record(UUID tenantId, UUID actorUserId, String action, String targetType, String targetId,
	                   Map<String, Object> payload) {
		audit.record(AuditEvent.builder()
				.tenantId(tenantId)
				.actorUserId(actorUserId)
				.action(action)
				.targetType(targetType)
				.targetId(targetId)
				.payload(payload)
				.ip(clientIp())
				.build());
	}

	private static Jwt currentJwt() {
		var auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth instanceof JwtAuthenticationToken t) {
			return t.getToken();
		}
		return null;
	}

	private static UUID safeUuid(String raw) {
		if (raw == null) return null;
		try { return UUID.fromString(raw); } catch (IllegalArgumentException e) { return null; }
	}

	private static String clientIp() {
		var attrs = RequestContextHolder.getRequestAttributes();
		if (attrs instanceof ServletRequestAttributes s) {
			HttpServletRequest req = s.getRequest();
			String fwd = req.getHeader("X-Forwarded-For");
			if (fwd != null && !fwd.isBlank()) {
				return fwd.split(",")[0].trim();
			}
			return req.getRemoteAddr();
		}
		return null;
	}
}
