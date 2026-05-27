package rw.equitrack.assetcore.media;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import rw.equitrack.shared.tenant.TenantContext;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class MediaClient {

	public static final String ASSET_PICTURES = "asset-pictures";
	public static final String CUSTODY_PROOFS = "custody-proofs";

	private final RestTemplate http = new RestTemplate();
	private final String baseUrl;

	public MediaClient(@Value("${media.service.url:http://localhost:18086}") String baseUrl) {
		this.baseUrl = baseUrl;
	}

	public List<StoredObject> upload(String bucket, MultipartFile[] files) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.MULTIPART_FORM_DATA);
		UUID tenant = TenantContext.get();
		if (tenant != null) headers.add("X-Tenant-Id", tenant.toString());

		MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
		for (MultipartFile f : files) {
			body.add("files", asResource(f));
		}
		HttpEntity<MultiValueMap<String, Object>> req = new HttpEntity<>(body, headers);
		ResponseEntity<StoredObject[]> resp = http.exchange(
				baseUrl + "/media/" + bucket + "/objects",
				HttpMethod.POST, req, StoredObject[].class);
		StoredObject[] out = resp.getBody();
		if (out == null) throw new RestClientException("media-service returned empty body");
		return Arrays.asList(out);
	}

	public boolean exists(String bucket, String key) {
		try {
			ResponseEntity<Map<String, Boolean>> resp = http.exchange(
					baseUrl + "/media/" + bucket + "/exists/" + key,
					HttpMethod.GET, null,
					(Class<Map<String, Boolean>>) (Class) Map.class);
			Map<String, Boolean> body = resp.getBody();
			return body != null && Boolean.TRUE.equals(body.get("exists"));
		} catch (RestClientException e) {
			return false;
		}
	}

	public void deleteQuietly(String bucket, String key) {
		try {
			http.delete(baseUrl + "/media/" + bucket + "/objects/" + key);
		} catch (RestClientException ignored) {
			// best-effort cleanup
		}
	}

	private static ByteArrayResource asResource(MultipartFile f) {
		try {
			byte[] bytes = f.getBytes();
			return new ByteArrayResource(bytes) {
				@Override public String getFilename() {
					return f.getOriginalFilename() != null ? f.getOriginalFilename() : "file";
				}
				@Override public long contentLength() { return bytes.length; }
			};
		} catch (IOException e) {
			throw new RestClientException("failed to read multipart file", e);
		}
	}

	public record StoredObject(String key, String contentType, long sizeBytes, String originalName) {}
}
