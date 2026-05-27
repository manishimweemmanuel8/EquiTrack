package rw.equitrack.audit.consumer;

import org.junit.jupiter.api.Test;
import rw.equitrack.audit.domain.AuditEvent;
import rw.equitrack.audit.repo.AuditEventRepository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AssetLifecycleConsumerIdempotencyTest {

	private final AuditEventRepository repo = mock(AuditEventRepository.class);
	private final AssetLifecycleConsumer consumer = new AssetLifecycleConsumer(repo);

	private LifecycleEventPayload payload(String eventId) {
		return new LifecycleEventPayload(eventId, OffsetDateTime.now(),
				UUID.randomUUID(), UUID.randomUUID(), "REGISTERED",
				null, "REGISTERED", null, null, null);
	}

	@Test
	void firstEventIsPersisted() {
		when(repo.existsById("e1")).thenReturn(false);
		consumer.onEvent(payload("e1"));
		verify(repo).save(any(AuditEvent.class));
	}

	@Test
	void duplicateEventIsIgnored() {
		when(repo.existsById("e1")).thenReturn(true);
		consumer.onEvent(payload("e1"));
		verify(repo, never()).save(any(AuditEvent.class));
	}

	@Test
	void missingEventIdIsDropped() {
		consumer.onEvent(new LifecycleEventPayload(null, OffsetDateTime.now(),
				UUID.randomUUID(), UUID.randomUUID(), "REGISTERED", null, "REGISTERED", null, null, null));
		verify(repo, never()).save(any(AuditEvent.class));
		verify(repo, never()).existsById(any());
	}
}
