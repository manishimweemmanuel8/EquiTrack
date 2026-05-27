package rw.equitrack.organization.tenant;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.UUID;

/**
 * Activates Hibernate's tenantFilter on the current Session before any
 * @Transactional method in rw.equitrack.organization.web or .repo runs.
 * Doing it inside the transaction ensures the filter lands on the same
 * Session that the repositories will use for queries.
 */
@Aspect
@Component
public class HibernateTenantFilterAspect {

	@PersistenceContext
	private EntityManager em;

	@Before("execution(* rw.equitrack.organization.web..*(..)) || execution(* rw.equitrack.organization.repo..*(..))")
	public void enableTenantFilter() {
		UUID tenantId = TenantContext.getOrNull();
		if (tenantId == null) {
			return;
		}
		try {
			Session session = em.unwrap(Session.class);
			if (session.getEnabledFilter("tenantFilter") == null) {
				session.enableFilter("tenantFilter").setParameter("tenantId", tenantId);
			}
		} catch (IllegalStateException ignored) {
			// No active session — non-transactional path; safe to ignore.
		}
	}
}
