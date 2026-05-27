package rw.equitrack.media;

import java.util.Locale;

/**
 * Logical bucket owners served by media-service. Each kind maps to a dedicated
 * MinIO bucket per ADR-018 (bucket-per-service).
 */
public enum BucketKind {
	ASSET_PICTURES("asset-pictures"),
	CUSTODY_PROOFS("custody-proofs");

	private final String slug;

	BucketKind(String slug) {
		this.slug = slug;
	}

	public String slug() {
		return slug;
	}

	public static BucketKind fromSlug(String s) {
		if (s == null) throw new IllegalArgumentException("bucket slug required");
		String norm = s.toLowerCase(Locale.ROOT);
		for (BucketKind k : values()) {
			if (k.slug.equals(norm)) return k;
		}
		throw new IllegalArgumentException("unknown bucket: " + s);
	}
}
