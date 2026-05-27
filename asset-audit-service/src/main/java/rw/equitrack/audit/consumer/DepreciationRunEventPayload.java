package rw.equitrack.audit.consumer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DepreciationRunEventPayload(
		UUID runId,
		UUID tenantId,
		UUID orgNodeId,
		LocalDate period,
		String method,
		String checksum,
		List<Line> lines) {

	public record Line(
			UUID assetId,
			String method,
			String status,
			BigDecimal cost,
			BigDecimal salvageValue,
			BigDecimal periodDepreciation,
			BigDecimal accumulatedDepreciation,
			BigDecimal netBookValue) {}
}
