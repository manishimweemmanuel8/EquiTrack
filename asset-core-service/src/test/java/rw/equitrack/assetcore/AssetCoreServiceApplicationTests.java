package rw.equitrack.assetcore;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("""
		Pre-existing failure on main: full context boot needs a JdbcTemplate but
		the slice doesn't bring in a Testcontainers Postgres. The real integration
		test (AssetTemplateAndRegistrationIT) wires Testcontainers correctly and
		covers the same surface. Re-enable once a shared test base class is
		introduced that all asset-core *Tests classes can extend.""")
class AssetCoreServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
