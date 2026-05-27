package rw.equitrack.organization;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Base for organization-service integration tests. Boots a real Postgres 17
 * container with ltree + uuid-ossp extensions so Flyway V1/V2 migrations apply
 * exactly as in production.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("it")
@Testcontainers
public abstract class AbstractPostgresIT {

	@SuppressWarnings("resource")
	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
			DockerImageName.parse("postgis/postgis:17-3.5").asCompatibleSubstituteFor("postgres"))
			.withDatabaseName("equitrack")
			.withUsername("equitrack")
			.withPassword("equitrack")
			.withInitScript("init/create-schema.sql");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void registerPgProps(DynamicPropertyRegistry r) {
		r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
		r.add("spring.datasource.username", POSTGRES::getUsername);
		r.add("spring.datasource.password", POSTGRES::getPassword);
		r.add("spring.flyway.schemas", () -> "organization");
		r.add("spring.flyway.default-schema", () -> "organization");
	}
}
