package rw.equitrack.depreciation.service;

import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LineResult(
		LineStatus status,
		String skipReason,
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
		BigDecimal decliningRate
) {
	public static LineResult missing(String reason) {
		return new LineResult(LineStatus.SKIPPED_MISSING_INPUT, reason,
				null, null, null, null, null, null, null, null, null, null, null, null);
	}
}
