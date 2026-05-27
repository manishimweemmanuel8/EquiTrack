package rw.equitrack.audit.consumer;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import rw.equitrack.audit.domain.DepreciationLineDoc;
import rw.equitrack.audit.repo.DepreciationLineRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DepreciationEventConsumerIdempotencyTest {

	private final DepreciationLineRepository repo = mock(DepreciationLineRepository.class);
	private final DepreciationEventConsumer consumer = new DepreciationEventConsumer(repo);

	private DepreciationRunEventPayload payload(UUID runId, UUID assetId) {
		return new DepreciationRunEventPayload(runId, UUID.randomUUID(), UUID.randomUUID(),
				LocalDate.of(2026, 5, 1), "STRAIGHT_LINE", "abc",
				List.of(new DepreciationRunEventPayload.Line(assetId, "STRAIGHT_LINE", "OK",
						new BigDecimal("1000"), BigDecimal.ZERO,
						new BigDecimal("20"), new BigDecimal("20"), new BigDecimal("980"))));
	}

	@Test
	void firstEventIsPersisted() {
		consumer.onEvent(payload(UUID.randomUUID(), UUID.randomUUID()));
		verify(repo).save(any(DepreciationLineDoc.class));
	}

	@Test
	void duplicateKeyIsSwallowed() {
		when(repo.save(any(DepreciationLineDoc.class)))
				.thenThrow(new DuplicateKeyException("dup"));
		consumer.onEvent(payload(UUID.randomUUID(), UUID.randomUUID()));
		verify(repo).save(any(DepreciationLineDoc.class));
	}

	@Test
	void missingRunIdIsDropped() {
		consumer.onEvent(new DepreciationRunEventPayload(null, UUID.randomUUID(), UUID.randomUUID(),
				LocalDate.of(2026, 5, 1), "STRAIGHT_LINE", "abc", List.of()));
		verify(repo, never()).save(any());
	}
}
