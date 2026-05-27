package rw.equitrack.depreciation.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import rw.equitrack.shared.tenant.TenantContext;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
public class AssetCoreClient {

	private final RestTemplate http = new RestTemplate();
	private final String baseUrl;

	public AssetCoreClient(@Value("${asset-core.base-url:http://localhost:18082}") String baseUrl) {
		this.baseUrl = baseUrl;
	}

	public List<AssetDto> listAssets(UUID orgNodeId, int page, int size) {
		HttpHeaders headers = new HttpHeaders();
		UUID tenant = TenantContext.getOrNull();
		if (tenant != null) headers.add("X-Tenant-Id", tenant.toString());

		String url = UriComponentsBuilder.fromHttpUrl(baseUrl + "/assets")
				.queryParam("orgNodeId", orgNodeId)
				.queryParam("page", page)
				.queryParam("size", size)
				.toUriString();

		ResponseEntity<AssetDto[]> resp = http.exchange(
				url, HttpMethod.GET, new HttpEntity<>(headers), AssetDto[].class);
		AssetDto[] body = resp.getBody();
		return body == null ? List.of() : Arrays.asList(body);
	}

	public record AssetDto(
			UUID id,
			UUID orgNodeId,
			UUID templateId,
			Integer templateVersion,
			JsonNode attributes,
			String lifecycleStatus
	) {}
}
