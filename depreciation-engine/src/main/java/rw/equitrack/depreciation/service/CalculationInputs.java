package rw.equitrack.depreciation.service;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CalculationInputs(
		BigDecimal cost,
		BigDecimal salvageValue,
		Integer usefulLifeMonths,
		LocalDate inServiceDate,
		LocalDate asOf,
		BigDecimal decliningRate,
		BigDecimal unitsProducedThisPeriod,
		BigDecimal totalExpectedUnits,
		BigDecimal priorAccumulated
) {}
