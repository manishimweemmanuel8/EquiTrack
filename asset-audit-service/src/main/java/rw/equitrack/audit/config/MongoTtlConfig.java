package rw.equitrack.audit.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

import java.time.Duration;

/**
 * Statutory audit (asset lifecycle, depreciation_lines) is retained per IFRS
 * for the asset's life + 7y — held in primary collections, never expired.
 *
 * "Operational" audit (auth events, request traces stored for triage) is fine
 * to drop after 13 months. We enforce that with a TTL index keyed on `at`.
 *
 * GDPR per-tenant erasure is handled separately by scripts/dr/tenant-delete.sh.
 */
@Configuration
public class MongoTtlConfig {

	private static final Logger log = LoggerFactory.getLogger(MongoTtlConfig.class);

	private final MongoTemplate mongo;

	public MongoTtlConfig(MongoTemplate mongo) {
		this.mongo = mongo;
	}

	@EventListener(ApplicationReadyEvent.class)
	public void ensureTtl() {
		try {
			mongo.indexOps("auth_events").ensureIndex(
					new Index().on("at", Sort.Direction.ASC)
							.expire(Duration.ofDays(395))
							.named("auth_events_ttl"));
		} catch (RuntimeException e) {
			log.warn("Could not ensure auth_events TTL index — Mongo unreachable? {}", e.getMessage());
		}
	}
}
