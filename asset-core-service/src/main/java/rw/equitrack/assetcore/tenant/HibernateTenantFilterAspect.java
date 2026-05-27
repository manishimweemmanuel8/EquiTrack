package rw.equitrack.assetcore.tenant;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.hibernate.Session;
import org.springframework.stereotype.Component;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.UUID;

@Aspect
@Component
public class HibernateTenantFilterAspect {

	@PersistenceContext
	private EntityManager em;

	@Before("execution(* rw.equitrack.assetcore.web..*(..)) "
			+ "|| execution(* rw.equitrack.assetcore.repo..*(..)) "
			+ "|| execution(* rw.equitrack.assetcore.service..*(..))")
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
			// non-transactional path
		}
	}
}
