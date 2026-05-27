package rw.equitrack.depreciation.service;

import org.junit.jupiter.api.Test;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class UnitsOfProductionCalculatorTest {

	private final UnitsOfProductionCalculator calc = new UnitsOfProductionCalculator();

	private static CalculationInputs in(BigDecimal cost, BigDecimal salvage, BigDecimal totalUnits,
	                                    BigDecimal unitsThisPeriod, BigDecimal prior) {
		return new CalculationInputs(cost, salvage, 60,
				LocalDate.of(2026, 1, 1), LocalDate.of(2026, 5, 31),
				null, unitsThisPeriod, totalUnits, prior);
	}

	@Test
	void perUnitDepreciation_isAppliedToUnitsThisPeriod() {
		// (10000 - 0) / 1000 = 10 per unit; 50 units this period => 500
		LineResult r = calc.calculate(in(
				new BigDecimal("10000.00"), new BigDecimal("0.00"),
				new BigDecimal("1000"), new BigDecimal("50"), BigDecimal.ZERO));
		assertThat(r.status()).isEqualTo(LineStatus.OK);
		assertThat(r.periodDepreciation()).isEqualByComparingTo("500.00");
		assertThat(r.netBookValue()).isEqualByComparingTo("9500.00");
		assertThat(r.unitsProduced()).isEqualByComparingTo("50");
	}

	@Test
	void cumulativeCappedAtDepreciableBase() {
		LineResult r = calc.calculate(in(
				new BigDecimal("1000.00"), new BigDecimal("100.00"),
				new BigDecimal("100"), new BigDecimal("200"), BigDecimal.ZERO));
		assertThat(r.status()).isEqualTo(LineStatus.FULLY_DEPRECIATED);
		assertThat(r.netBookValue()).isEqualByComparingTo("100.00");
		assertThat(r.accumulatedDepreciation()).isEqualByComparingTo("900.00");
	}

	@Test
	void missingUnits_returnsSkipped() {
		LineResult r = calc.calculate(new CalculationInputs(
				new BigDecimal("1000.00"), new BigDecimal("0.00"), 60,
				LocalDate.of(2026, 1, 1), LocalDate.of(2026, 5, 31),
				null, null, new BigDecimal("100"), null));
		assertThat(r.status()).isEqualTo(LineStatus.SKIPPED_MISSING_INPUT);
	}

	@Test
	void missingTotalUnits_returnsSkipped() {
		LineResult r = calc.calculate(new CalculationInputs(
				new BigDecimal("1000.00"), new BigDecimal("0.00"), 60,
				LocalDate.of(2026, 1, 1), LocalDate.of(2026, 5, 31),
				null, new BigDecimal("10"), null, null));
		assertThat(r.status()).isEqualTo(LineStatus.SKIPPED_MISSING_INPUT);
	}
}
