package rw.equitrack.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Programmatic route definitions — preferred over YAML for cross-version stability
 * across spring-cloud-gateway property renames.
 */
@Configuration
public class RouteConfig {

	@Bean
	RouteLocator routes(RouteLocatorBuilder builder,
	                    @Value("${AUTH_SERVICE_URI:http://localhost:18081}") String authUri,
	                    @Value("${ORG_SERVICE_URI:http://localhost:18085}") String orgUri,
	                    @Value("${ASSET_CORE_SERVICE_URI:http://localhost:18082}") String assetCoreUri,
	                    @Value("${MEDIA_SERVICE_URI:http://localhost:18086}") String mediaUri,
	                    @Value("${DEPRECIATION_ENGINE_URI:http://localhost:18083}") String depreciationUri) {
		return builder.routes()
				.route("auth", r -> r.path("/api/auth/**")
						.filters(f -> f.stripPrefix(2))
						.uri(authUri))
				.route("organization", r -> r.path("/api/org/**")
						.filters(f -> f.stripPrefix(2))
						.uri(orgUri))
				.route("asset-core", r -> r.path("/api/asset-core/**")
						.filters(f -> f.stripPrefix(2))
						.uri(assetCoreUri))
				.route("media", r -> r.path("/api/media/**")
						.filters(f -> f.stripPrefix(1))
						.uri(mediaUri))
				.route("depreciation", r -> r.path("/api/depreciation/**")
						.filters(f -> f.stripPrefix(2))
						.uri(depreciationUri))
				.build();
	}
}
