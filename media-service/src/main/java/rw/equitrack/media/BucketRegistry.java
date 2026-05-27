package rw.equitrack.media;

import java.util.EnumMap;
import java.util.Map;

/**
 * Maps {@link BucketKind} to the concrete MinIO bucket name. Optionally prefixed
 * per environment via {@code minio.bucket-prefix} (e.g. {@code dev-asset-pictures}).
 */
public class BucketRegistry {

	private final Map<BucketKind, String> names = new EnumMap<>(BucketKind.class);

	public BucketRegistry(String prefix) {
		String p = (prefix == null || prefix.isBlank()) ? "" : prefix + "-";
		for (BucketKind k : BucketKind.values()) {
			names.put(k, p + k.slug());
		}
	}

	public String bucketFor(BucketKind kind) {
		return names.get(kind);
	}
}
