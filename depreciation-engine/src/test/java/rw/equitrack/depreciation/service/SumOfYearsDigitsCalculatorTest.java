package rw.equitrack.depreciation.service;

import org.junit.jupiter.api.Test;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SumOfYearsDigitsCalculatorTest {

	private final SumOfYearsDigitsCalculator calc = new SumOfYearsDigitsCalculator();

	private static CalculationInputs in(BigDecimal cost, BigDecimal salvage, Integer ulm,
	                                    LocalDate inSrv, LocalDate asOf) {
		return new CalculationInputs(cost, salvage, ulm, inSrv, asOf, null, null, null, null);
	}

	@Test
	void firstYear_takesLargestFraction() {
		// 5-year life, denom=15. Year 1 = 5/15 of (5000-0)=1666.67; monthly = 138.89
		// 12 months elapsed -> accumulated ~1666.67
		LineResult r = calc.calculate(in(
				new BigDecimal("5000.00"), new BigDecimal("0.00"), 60,
				LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)));
		assertThat(r.status()).isEqualTo(LineStatus.OK);
		assertThat(r.monthsElapsed()).isEqualTo(12);
		assertThat(r.accumulatedDepreciation()).isEqualByComparingTo("1666.68");
		assertThat(r.netBookValue()).isEqualByComparingTo("3333.32");
	}

	@Test
	void fullyDepreciated_atEndOfLife() {
		LineResult r = calc.calculate(in(
				new BigDecimal("5000.00"), new BigDecimal("0.00"), 60,
				LocalDate.of(2020, 1, 1), LocalDate.of(2030, 1, 1)));
		assertThat(r.status()).isEqualTo(LineStatus.FULLY_DEPRECIATED);
		assertThat(r.netBookValue()).isEqualByComparingTo("0.00");
	}

	@Test
	void missingInput_returnsSkipped() {
		LineResult r = calc.calculate(in(null, BigDecimal.ZERO, 24, LocalDate.now(), LocalDate.now()));
		assertThat(r.status()).isEqualTo(LineStatus.SKIPPED_MISSING_INPUT);
	}

	@Test
	void nonYearLife_returnsSkipped() {
		LineResult r = calc.calculate(in(
				new BigDecimal("1000"), new BigDecimal("0"), 18,
				LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1)));
		assertThat(r.status()).isEqualTo(LineStatus.SKIPPED_MISSING_INPUT);
	}
}
