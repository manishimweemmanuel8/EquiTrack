package rw.equitrack.assetcore;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AssetTemplateAndRegistrationIT extends AbstractAssetCoreIT {

	@Autowired TestRestTemplate rest;
	@Autowired JdbcTemplate jdbc;
	@Autowired ObjectMapper mapper;

	private static final String VEHICLE_SCHEMA = """
			{
			  "$schema": "https://json-schema.org/draft/2020-12/schema",
			  "type": "object",
			  "required": ["plate", "vin"],
			  "properties": {
			    "plate":       { "type": "string", "pattern": "^[A-Z0-9-]{3,12}$" },
			    "vin":         { "type": "string", "minLength": 5 },
			    "odometerKm":  { "type": "number", "minimum": 0 }
			  },
			  "additionalProperties": false
			}
			""";

	@Test
	void publish_register_validate_and_isolate_cross_tenant() throws Exception {
		UUID tenantA = UUID.randomUUID();
		UUID tenantB = UUID.randomUUID();
		UUID nodeA = UUID.randomUUID();
		UUID nodeB = UUID.randomUUID();
		jdbc.update("INSERT INTO organization.org_node(id, tenant_id) VALUES (?, ?)", nodeA, tenantA);
		jdbc.update("INSERT INTO organization.org_node(id, tenant_id) VALUES (?, ?)", nodeB, tenantB);

		// 1. Tenant A publishes "vehicle" v1
		ResponseEntity<Map> pub = rest.exchange(
				"/asset-templates", HttpMethod.POST,
				new HttpEntity<>(Map.of("code", "vehicle", "jsonSchema", mapper.readTree(VEHICLE_SCHEMA)),
						tenantHeaders(tenantA)), Map.class);
		assertThat(pub.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(pub.getBody()).containsEntry("version", 1);

		// 2. Republish bumps version to 2
		ResponseEntity<Map> pub2 = rest.exchange(
				"/asset-templates", HttpMethod.POST,
				new HttpEntity<>(Map.of("code", "vehicle", "jsonSchema", mapper.readTree(VEHICLE_SCHEMA)),
						tenantHeaders(tenantA)), Map.class);
		assertThat(pub2.getBody()).containsEntry("version", 2);

		// 3. Schema rejection: missing plate
		ResponseEntity<Map> bad = rest.exchange(
				"/assets", HttpMethod.POST,
				new HttpEntity<>(Map.of(
						"orgNodeId", nodeA.toString(),
						"templateCode", "vehicle",
						"attributes", mapper.readTree("{\"vin\":\"ABCDE\"}")),
						tenantHeaders(tenantA)), Map.class);
		assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
		assertThat(bad.getBody()).containsKey("violations");

		// 4. Happy path: tenant A registers a vehicle pinned to v2
		ResponseEntity<Map> ok = rest.exchange(
				"/assets", HttpMethod.POST,
				new HttpEntity<>(Map.of(
						"orgNodeId", nodeA.toString(),
						"templateCode", "vehicle",
						"attributes", mapper.readTree("{\"plate\":\"RAB123A\",\"vin\":\"VIN12345\"}")),
						tenantHeaders(tenantA)), Map.class);
		assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(ok.getBody()).containsEntry("templateVersion", 2);
		assertThat(ok.getBody()).containsEntry("lifecycleStatus", "REGISTERED");

		// 5. Cross-tenant: tenant B cannot reference tenant A's org_node
		ResponseEntity<Map> cross = rest.exchange(
				"/assets", HttpMethod.POST,
				new HttpEntity<>(Map.of(
						"orgNodeId", nodeA.toString(),
						"templateCode", "vehicle",
						"attributes", mapper.readTree("{\"plate\":\"RAB123A\",\"vin\":\"VIN12345\"}")),
						tenantHeaders(tenantB)), Map.class);
		assertThat(cross.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		Long countForB = jdbc.queryForObject(
				"SELECT count(*) FROM asset_core.asset WHERE tenant_id = ?", Long.class, tenantB);
		assertThat(countForB).isZero();
	}

	private HttpHeaders tenantHeaders(UUID tenantId) {
		HttpHeaders h = new HttpHeaders();
		h.set("X-Tenant-Id", tenantId.toString());
		h.setContentType(MediaType.APPLICATION_JSON);
		return h;
	}
}
