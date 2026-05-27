package rw.equitrack.media;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.credentials.Provider;
import io.minio.credentials.Credentials;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.vault.core.VaultTemplate;

@Configuration
@EnableScheduling
public class MinioConfig {

	private static final Logger log = LoggerFactory.getLogger(MinioConfig.class);

	@Value("${minio.endpoint:http://localhost:19010}")
	private String endpoint;

	@Value("${minio.access-key:equitrack}")
	private String accessKey;

	@Value("${minio.secret-key:equitrack-dev-secret}")
	private String secretKey;

	@Value("${minio.bucket-prefix:}")
	private String bucketPrefix;

	@Bean
	public BucketRegistry bucketRegistry() {
		return new BucketRegistry(bucketPrefix);
	}

	@Bean
	@ConditionalOnProperty(name = "minio.vault-enabled", havingValue = "true")
	public VaultMinioCredentialsProvider vaultMinioCredentialsProvider(
			VaultTemplate vaultTemplate,
			@Value("${minio.vault.credential-path:aws/creds/media-service-s3}") String path) {
		return new VaultMinioCredentialsProvider(vaultTemplate, path);
	}

	@Bean
	public MinioClient minioClient(
			org.springframework.beans.factory.ObjectProvider<VaultMinioCredentialsProvider> vaultProvider) {
		VaultMinioCredentialsProvider provider = vaultProvider.getIfAvailable();
		if (provider != null) {
			Provider creds = () -> {
				VaultMinioCredentialsProvider.Credentials c = provider.current();
				return new Credentials(c.accessKey(), c.secretKey(), null, null);
			};
			return MinioClient.builder()
					.endpoint(endpoint)
					.credentialsProvider(creds)
					.build();
		}
		log.info("Using static MinIO credentials (minio.vault-enabled=false)");
		return MinioClient.builder()
				.endpoint(endpoint)
				.credentials(accessKey, secretKey)
				.build();
	}

	@PostConstruct
	public void ensureBuckets() {
		// Lazily ensure buckets at startup. Idempotent; ignores duplicate errors.
		BucketRegistry registry = bucketRegistry();
		MinioClient client = MinioClient.builder()
				.endpoint(endpoint)
				.credentials(accessKey, secretKey)
				.build();
		for (BucketKind k : BucketKind.values()) {
			String bucket = registry.bucketFor(k);
			try {
				boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
				if (!exists) {
					client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
					log.info("Created MinIO bucket {}", bucket);
				}
			} catch (Exception e) {
				log.warn("Could not ensure bucket {}: {}", bucket, e.getMessage());
			}
		}
	}
}
