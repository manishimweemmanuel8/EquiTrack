package rw.equitrack.media;

import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/media")
public class MediaController {

	private final MediaService media;

	public MediaController(MediaService media) {
		this.media = media;
	}

	@PostMapping(path = "/{bucket}/objects", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<List<MediaService.StoredObject>> upload(
			@PathVariable("bucket") String bucket,
			@RequestHeader(value = "X-Tenant-Id", required = false) String tenantId,
			@RequestParam("files") MultipartFile[] files) throws Exception {
		if (files == null || files.length == 0) {
			return ResponseEntity.badRequest().build();
		}
		BucketKind kind = BucketKind.fromSlug(bucket);
		List<MediaService.StoredObject> out = new ArrayList<>(files.length);
		for (MultipartFile f : files) {
			out.add(media.upload(kind, tenantId, f));
		}
		return ResponseEntity.status(HttpStatus.CREATED).body(out);
	}

	@PostMapping(path = "/{bucket}/presigned-upload", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<MediaService.PresignedUpload> presignedUpload(
			@PathVariable("bucket") String bucket,
			@RequestHeader(value = "X-Tenant-Id", required = false) String tenantId,
			@RequestBody PresignRequest req) throws Exception {
		BucketKind kind = BucketKind.fromSlug(bucket);
		return ResponseEntity.ok(media.presignedUpload(kind, tenantId,
				req.filename(), req.contentType(), req.contentLength()));
	}

	@GetMapping("/{bucket}/objects/{*key}")
	public ResponseEntity<InputStreamResource> get(@PathVariable("bucket") String bucket,
	                                               @PathVariable("key") String key) throws Exception {
		BucketKind kind = BucketKind.fromSlug(bucket);
		String objectKey = stripLeading(key);
		MediaService.StreamedObject obj = media.get(kind, objectKey);
		HttpHeaders headers = new HttpHeaders();
		if (obj.contentType() != null) headers.setContentType(MediaType.parseMediaType(obj.contentType()));
		headers.setContentLength(obj.sizeBytes());
		return ResponseEntity.ok().headers(headers).body(new InputStreamResource(obj.stream()));
	}

	@GetMapping("/{bucket}/presigned/{*key}")
	public ResponseEntity<MediaService.PresignedDownload> presignedGet(
			@PathVariable("bucket") String bucket,
			@PathVariable("key") String key) throws Exception {
		BucketKind kind = BucketKind.fromSlug(bucket);
		return ResponseEntity.ok(media.presignedGet(kind, stripLeading(key)));
	}

	@GetMapping("/{bucket}/exists/{*key}")
	public ResponseEntity<Map<String, Boolean>> exists(@PathVariable("bucket") String bucket,
	                                                   @PathVariable("key") String key) throws Exception {
		BucketKind kind = BucketKind.fromSlug(bucket);
		return ResponseEntity.ok(Map.of("exists", media.exists(kind, stripLeading(key))));
	}

	@DeleteMapping("/{bucket}/objects/{*key}")
	public ResponseEntity<Void> delete(@PathVariable("bucket") String bucket,
	                                   @PathVariable("key") String key) throws Exception {
		BucketKind kind = BucketKind.fromSlug(bucket);
		media.delete(kind, stripLeading(key));
		return ResponseEntity.noContent().build();
	}

	private static String stripLeading(String key) {
		return key.startsWith("/") ? key.substring(1) : key;
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
		return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
	}

	public record PresignRequest(String filename, String contentType, long contentLength) {}
}
