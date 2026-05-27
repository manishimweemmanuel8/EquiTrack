package rw.equitrack.depreciation.config;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.time.OffsetDateTime;
import java.util.Optional;

@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "offsetDateTimeProvider")
@EntityScan(basePackages = {"rw.equitrack.depreciation.domain", "rw.equitrack.shared.domain"})
public class JpaConfig {

	@Bean
	DateTimeProvider offsetDateTimeProvider() {
		return () -> Optional.of(OffsetDateTime.now());
	}
}
