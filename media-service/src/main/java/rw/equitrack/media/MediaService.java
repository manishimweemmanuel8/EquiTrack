package rw.equitrack.media;

import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import io.minio.http.Method;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class MediaService {

	private static final long MAX_BYTES = 10L * 1024 * 1024;
	private static final DateTimeFormatter YYYY_MM = DateTimeFormatter.ofPattern("yyyy/MM");
	private static final int PRESIGN_PUT_SECONDS = 15 * 60;
	private static final int PRESIGN_GET_SECONDS = 10 * 60;

	private final MinioClient client;
	private final BucketRegistry buckets;

	public MediaService(MinioClient client, BucketRegistry buckets) {
		this.client = client;
		this.buckets = buckets;
	}

	public StoredObject upload(BucketKind bucketKind, String tenantId, MultipartFile file) throws Exception {
		if (file.isEmpty()) {
			throw new IllegalArgumentException("empty file");
		}
		if (file.getSize() > MAX_BYTES) {
			throw new IllegalArgumentException("file exceeds 10MB limit");
		}
		String ct = file.getContentType();
		validateContentType(ct);
		String key = buildKey(tenantId, file.getOriginalFilename());

		try (InputStream in = file.getInputStream()) {
			client.putObject(PutObjectArgs.builder()
					.bucket(buckets.bucketFor(bucketKind))
					.object(key)
					.stream(in, file.getSize(), -1)
					.contentType(ct)
					.build());
		}
		return new StoredObject(key, ct, file.getSize(), file.getOriginalFilename());
	}

	public StreamedObject get(BucketKind bucketKind, String key) throws Exception {
		String bucket = buckets.bucketFor(bucketKind);
		StatObjectResponse stat = client.statObject(StatObjectArgs.builder()
				.bucket(bucket).object(key).build());
		GetObjectResponse body = client.getObject(GetObjectArgs.builder()
				.bucket(bucket).object(key).build());
		return new StreamedObject(body, stat.contentType(), stat.size());
	}

	public void delete(BucketKind bucketKind, String key) throws Exception {
		client.removeObject(RemoveObjectArgs.builder()
				.bucket(buckets.bucketFor(bucketKind)).object(key).build());
	}

	public PresignedUpload presignedUpload(BucketKind bucketKind, String tenantId,
	                                       String filename, String contentType, long contentLength) throws Exception {
		if (contentLength <= 0 || contentLength > MAX_BYTES) {
			throw new IllegalArgumentException("contentLength must be between 1 and " + MAX_BYTES);
		}
		validateContentType(contentType);
		String key = buildKey(tenantId, filename);
		String url = client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
				.bucket(buckets.bucketFor(bucketKind))
				.object(key)
				.method(Method.PUT)
				.expiry(PRESIGN_PUT_SECONDS, TimeUnit.SECONDS)
				.build());
		return new PresignedUpload(url, key, contentType,
				Instant.now().plusSeconds(PRESIGN_PUT_SECONDS).toString());
	}

	public PresignedDownload presignedGet(BucketKind bucketKind, String key) throws Exception {
		String url = client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
				.bucket(buckets.bucketFor(bucketKind))
				.object(key)
				.method(Method.GET)
				.expiry(PRESIGN_GET_SECONDS, TimeUnit.SECONDS)
				.build());
		return new PresignedDownload(url, Instant.now().plusSeconds(PRESIGN_GET_SECONDS).toString());
	}

	public boolean exists(BucketKind bucketKind, String key) throws Exception {
		try {
			client.statObject(StatObjectArgs.builder()
					.bucket(buckets.bucketFor(bucketKind)).object(key).build());
			return true;
		} catch (ErrorResponseException e) {
			if ("NoSuchKey".equals(e.errorResponse().code())) return false;
			throw e;
		}
	}

	private void validateContentType(String ct) {
		if (ct == null || !ct.startsWith("image/")) {
			throw new IllegalArgumentException("only image/* content types are allowed");
		}
	}

	private String buildKey(String tenantId, String originalFilename) {
		String safeName = sanitize(originalFilename);
		return "%s/%s/%s-%s".formatted(
				tenantId == null ? "unknown" : tenantId,
				LocalDate.now().format(YYYY_MM),
				UUID.randomUUID(),
				safeName);
	}

	private static String sanitize(String name) {
		if (name == null || name.isBlank()) return "file";
		String base = name.replaceAll("[^A-Za-z0-9._-]", "_");
		return base.length() > 80 ? base.substring(base.length() - 80) : base;
	}

	public record StoredObject(String key, String contentType, long sizeBytes, String originalName) {}
	public record PresignedUpload(String url, String key, String contentType, String expiresAt) {}
	public record PresignedDownload(String url, String expiresAt) {}
	public record StreamedObject(InputStream stream, String contentType, long sizeBytes) implements AutoCloseable {
		@Override public void close() throws IOException { stream.close(); }
	}
}
