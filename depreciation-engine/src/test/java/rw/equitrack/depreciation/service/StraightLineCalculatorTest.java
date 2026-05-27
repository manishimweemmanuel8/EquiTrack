package rw.equitrack.depreciation.service;

import org.junit.jupiter.api.Test;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class StraightLineCalculatorTest {

	private final StraightLineCalculator calc = new StraightLineCalculator();

	private static CalculationInputs in(BigDecimal cost, BigDecimal salvage, Integer ulm,
	                                    LocalDate inSrv, LocalDate asOf) {
		return new CalculationInputs(cost, salvage, ulm, inSrv, asOf, null, null, null, null);
	}

	@Test
	void midLife_computesAccumulatedAndNbv() {
		LineResult r = calc.calculate(in(
				new BigDecimal("12000.00"), new BigDecimal("0.00"), 60,
				LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30)));
		assertThat(r.status()).isEqualTo(LineStatus.OK);
		assertThat(r.monthsElapsed()).isEqualTo(6);
		assertThat(r.monthlyDepreciation()).isEqualByComparingTo("200.00");
		assertThat(r.accumulatedDepreciation()).isEqualByComparingTo("1200.00");
		assertThat(r.netBookValue()).isEqualByComparingTo("10800.00");
	}

	@Test
	void fullyDepreciated_clampsAtUsefulLife() {
		LineResult r = calc.calculate(in(
				new BigDecimal("1200.00"), new BigDecimal("0.00"), 12,
				LocalDate.of(2020, 1, 1), LocalDate.of(2026, 5, 1)));
		assertThat(r.status()).isEqualTo(LineStatus.FULLY_DEPRECIATED);
		assertThat(r.monthsElapsed()).isEqualTo(12);
		assertThat(r.netBookValue()).isEqualByComparingTo("0.00");
	}

	@Test
	void respectsSalvageFloor() {
		LineResult r = calc.calculate(in(
				new BigDecimal("1000.00"), new BigDecimal("100.00"), 10,
				LocalDate.of(2020, 1, 1), LocalDate.of(2030, 1, 1)));
		assertThat(r.netBookValue()).isEqualByComparingTo("100.00");
	}

	@Test
	void missingInput_returnsSkipped() {
		LineResult r = calc.calculate(in(null, BigDecimal.ZERO, 12, LocalDate.now(), LocalDate.now()));
		assertThat(r.status()).isEqualTo(LineStatus.SKIPPED_MISSING_INPUT);
	}

	@Test
	void identicalInputs_yieldIdenticalResult() {
		LineResult a = calc.calculate(in(
				new BigDecimal("5000.00"), new BigDecimal("500.00"), 36,
				LocalDate.of(2024, 3, 15), LocalDate.of(2026, 5, 31)));
		LineResult b = calc.calculate(in(
				new BigDecimal("5000.00"), new BigDecimal("500.00"), 36,
				LocalDate.of(2024, 3, 15), LocalDate.of(2026, 5, 31)));
		assertThat(a).isEqualTo(b);
	}
}
