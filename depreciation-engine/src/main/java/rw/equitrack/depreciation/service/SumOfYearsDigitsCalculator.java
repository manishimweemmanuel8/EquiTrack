package rw.equitrack.depreciation.service;

import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.domain.DepreciationMethod;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;

/**
 * Sum-of-years'-digits depreciation.
 * For useful life N years, year k (1-indexed) takes (N - k + 1) / (N(N+1)/2)
 * of the depreciable base. Monthly = annual / 12.
 */
@Component
public class SumOfYearsDigitsCalculator implements DepreciationCalculator {

	private static final int SCALE = StraightLineCalculator.SCALE;
	private static final RoundingMode RM = StraightLineCalculator.RM;

	@Override
	public DepreciationMethod method() {
		return DepreciationMethod.SUM_OF_YEARS_DIGITS;
	}

	@Override
	public LineResult calculate(CalculationInputs in) {
		if (in.cost() == null || in.salvageValue() == null || in.usefulLifeMonths() == null
				|| in.inServiceDate() == null || in.asOf() == null) {
			return LineResult.missing("missing required input(s)");
		}
		if (in.usefulLifeMonths() <= 0 || in.usefulLifeMonths() % 12 != 0) {
			return LineResult.missing("usefulLifeMonths must be > 0 and a multiple of 12 for SYD");
		}
		if (in.cost().signum() < 0 || in.salvageValue().signum() < 0) return LineResult.missing("negative cost/salvage");
		if (in.salvageValue().compareTo(in.cost()) > 0) return LineResult.missing("salvage exceeds cost");

		int years = in.usefulLifeMonths() / 12;
		BigDecimal denom = BigDecimal.valueOf((long) years * (years + 1) / 2);
		BigDecimal depreciableBase = in.cost().subtract(in.salvageValue());

		YearMonth asOfYm = YearMonth.from(in.asOf());
		YearMonth inServiceYm = YearMonth.from(in.inServiceDate());
		int rawMonths = (int) java.time.temporal.ChronoUnit.MONTHS.between(inServiceYm, asOfYm) + 1;
		int monthsElapsed = Math.max(0, Math.min(in.usefulLifeMonths(), rawMonths));

		BigDecimal accumulated = BigDecimal.ZERO.setScale(SCALE, RM);
		BigDecimal lastMonthly = BigDecimal.ZERO.setScale(SCALE, RM);

		int monthsConsumed = 0;
		for (int k = 1; k <= years && monthsConsumed < monthsElapsed; k++) {
			BigDecimal fraction = BigDecimal.valueOf(years - k + 1).divide(denom, 12, RM);
			BigDecimal annual = depreciableBase.multiply(fraction).setScale(SCALE, RM);
			BigDecimal monthly = annual.divide(BigDecimal.valueOf(12), SCALE, RM);
			int monthsInYear = Math.min(12, monthsElapsed - monthsConsumed);
			BigDecimal addInYear = monthly.multiply(BigDecimal.valueOf(monthsInYear)).setScale(SCALE, RM);
			accumulated = accumulated.add(addInYear);
			lastMonthly = monthly;
			monthsConsumed += monthsInYear;
		}
		if (accumulated.compareTo(depreciableBase) > 0) accumulated = depreciableBase.setScale(SCALE, RM);
		BigDecimal nbv = in.cost().subtract(accumulated).setScale(SCALE, RM);
		BigDecimal periodDep = monthsElapsed > 0 && monthsElapsed <= in.usefulLifeMonths()
				? lastMonthly : BigDecimal.ZERO.setScale(SCALE, RM);
		LineStatus status = monthsElapsed >= in.usefulLifeMonths()
				? LineStatus.FULLY_DEPRECIATED : LineStatus.OK;

		return new LineResult(
				status, null,
				in.cost().setScale(SCALE, RM),
				in.salvageValue().setScale(SCALE, RM),
				in.usefulLifeMonths(),
				in.inServiceDate(),
				monthsElapsed,
				lastMonthly,
				periodDep,
				accumulated,
				nbv,
				null, null, null);
	}
}
