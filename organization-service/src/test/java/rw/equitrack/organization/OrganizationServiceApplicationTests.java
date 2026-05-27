package rw.equitrack.organization;

import org.junit.jupiter.api.Test;

class OrganizationServiceApplicationTests extends AbstractPostgresIT {

	@Test
	void contextLoads() {
		// Verified by AbstractPostgresIT bootstrapping the full Spring context
		// against a real Postgres 17 container with Flyway-applied migrations.
	}
}
