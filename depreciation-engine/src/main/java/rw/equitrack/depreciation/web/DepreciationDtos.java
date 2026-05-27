package rw.equitrack.depreciation.web;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;

public class DepreciationDtos {

	public record TriggerRunRequest(
			@NotNull UUID orgNodeId,
			@NotNull @JsonFormat(pattern = "yyyy-MM") YearMonth period,
			Map<UUID, BigDecimal> unitsProducedByAsset) {}

	public record RunResponse(
			UUID id,
			UUID orgNodeId,
			LocalDate period,
			String method,
			String status,
			String checksum,
			int lineCount,
			String error,
			OffsetDateTime createdAt,
			OffsetDateTime completedAt) {}

	public record LineResponse(
			UUID id,
			UUID runId,
			UUID assetId,
			String method,
			BigDecimal cost,
			BigDecimal salvageValue,
			Integer usefulLifeMonths,
			LocalDate inServiceDate,
			Integer monthsElapsed,
			BigDecimal monthlyDepreciation,
			BigDecimal periodDepreciation,
			BigDecimal accumulatedDepreciation,
			BigDecimal netBookValue,
			BigDecimal unitsProduced,
			BigDecimal totalExpectedUnits,
			BigDecimal decliningRate,
			String status,
			String skipReason) {}
}
