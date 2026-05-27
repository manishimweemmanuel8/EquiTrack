package rw.equitrack.depreciation.service;

import org.junit.jupiter.api.Test;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DecliningBalanceCalculatorTest {

	private final DecliningBalanceCalculator calc = new DecliningBalanceCalculator();

	private static CalculationInputs in(BigDecimal cost, BigDecimal salvage, Integer ulm,
	                                    LocalDate inSrv, LocalDate asOf, BigDecimal rate) {
		return new CalculationInputs(cost, salvage, ulm, inSrv, asOf, rate, null, null, null);
	}

	@Test
	void firstMonth_appliesMonthlyRateToCost() {
		// 5-year life, double-declining => annual 40%, monthly ~3.333%.
		// month 1: 10000 * 0.4/12 = ~333.33
		LineResult r = calc.calculate(in(
				new BigDecimal("10000.00"), new BigDecimal("0.00"), 60,
				LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31), null));
		assertThat(r.status()).isEqualTo(LineStatus.OK);
		assertThat(r.monthsElapsed()).isEqualTo(1);
		assertThat(r.periodDepreciation()).isEqualByComparingTo("333.33");
		assertThat(r.netBookValue()).isEqualByComparingTo("9666.67");
	}

	@Test
	void salvageFloor_isRespected() {
		LineResult r = calc.calculate(in(
				new BigDecimal("1000.00"), new BigDecimal("100.00"), 60,
				LocalDate.of(2020, 1, 1), LocalDate.of(2030, 1, 1), new BigDecimal("0.5")));
		assertThat(r.netBookValue()).isEqualByComparingTo("100.00");
		assertThat(r.status()).isEqualTo(LineStatus.FULLY_DEPRECIATED);
	}

	@Test
	void missingInput_returnsSkipped() {
		LineResult r = calc.calculate(in(null, BigDecimal.ZERO, 12, LocalDate.now(), LocalDate.now(), null));
		assertThat(r.status()).isEqualTo(LineStatus.SKIPPED_MISSING_INPUT);
	}

	@Test
	void identicalInputs_yieldIdenticalResult() {
		LineResult a = calc.calculate(in(
				new BigDecimal("5000.00"), new BigDecimal("500.00"), 60,
				LocalDate.of(2024, 1, 1), LocalDate.of(2026, 5, 31), null));
		LineResult b = calc.calculate(in(
				new BigDecimal("5000.00"), new BigDecimal("500.00"), 60,
				LocalDate.of(2024, 1, 1), LocalDate.of(2026, 5, 31), null));
		assertThat(a).isEqualTo(b);
	}
}
