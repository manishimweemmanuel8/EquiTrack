package rw.equitrack.depreciation.service;

import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.domain.DepreciationMethod;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;

/**
 * Declining-balance depreciation. Applies a constant rate to the opening
 * net book value each period; floors at salvage.
 * Default rate = 2 / usefulLifeYears (double-declining) if not specified.
 */
@Component
public class DecliningBalanceCalculator implements DepreciationCalculator {

	private static final int SCALE = StraightLineCalculator.SCALE;
	private static final RoundingMode RM = StraightLineCalculator.RM;

	@Override
	public DepreciationMethod method() {
		return DepreciationMethod.DECLINING_BALANCE;
	}

	@Override
	public LineResult calculate(CalculationInputs in) {
		if (in.cost() == null || in.salvageValue() == null || in.usefulLifeMonths() == null
				|| in.inServiceDate() == null || in.asOf() == null) {
			return LineResult.missing("missing required input(s)");
		}
		if (in.usefulLifeMonths() <= 0) return LineResult.missing("usefulLifeMonths must be > 0");
		if (in.cost().signum() < 0 || in.salvageValue().signum() < 0) return LineResult.missing("negative cost/salvage");
		if (in.salvageValue().compareTo(in.cost()) > 0) return LineResult.missing("salvage exceeds cost");

		BigDecimal usefulLifeYears = new BigDecimal(in.usefulLifeMonths()).divide(BigDecimal.valueOf(12), 10, RM);
		BigDecimal annualRate = in.decliningRate() != null
				? in.decliningRate()
				: BigDecimal.valueOf(2).divide(usefulLifeYears, 10, RM);
		BigDecimal monthlyRate = annualRate.divide(BigDecimal.valueOf(12), 12, RM);

		YearMonth asOfYm = YearMonth.from(in.asOf());
		YearMonth inServiceYm = YearMonth.from(in.inServiceDate());
		int rawMonths = (int) java.time.temporal.ChronoUnit.MONTHS.between(inServiceYm, asOfYm) + 1;
		int monthsElapsed = Math.max(0, Math.min(in.usefulLifeMonths(), rawMonths));

		BigDecimal salvage = in.salvageValue().setScale(SCALE, RM);
		BigDecimal nbv = in.cost().setScale(SCALE, RM);
		BigDecimal accumulated = BigDecimal.ZERO.setScale(SCALE, RM);
		BigDecimal lastPeriodDep = BigDecimal.ZERO.setScale(SCALE, RM);

		for (int m = 1; m <= monthsElapsed; m++) {
			BigDecimal dep = nbv.multiply(monthlyRate).setScale(SCALE, RM);
			BigDecimal maxRemaining = nbv.subtract(salvage);
			if (maxRemaining.signum() < 0) maxRemaining = BigDecimal.ZERO.setScale(SCALE, RM);
			if (dep.compareTo(maxRemaining) > 0) dep = maxRemaining;
			accumulated = accumulated.add(dep);
			nbv = nbv.subtract(dep);
			lastPeriodDep = dep;
		}

		LineStatus status = nbv.compareTo(salvage) <= 0 || monthsElapsed >= in.usefulLifeMonths()
				? LineStatus.FULLY_DEPRECIATED : LineStatus.OK;
		BigDecimal periodDep = monthsElapsed > 0 ? lastPeriodDep : BigDecimal.ZERO.setScale(SCALE, RM);

		return new LineResult(
				status, null,
				in.cost().setScale(SCALE, RM),
				salvage,
				in.usefulLifeMonths(),
				in.inServiceDate(),
				monthsElapsed,
				null,
				periodDep,
				accumulated,
				nbv.setScale(SCALE, RM),
				null, null,
				annualRate.setScale(6, RM));
	}
}
