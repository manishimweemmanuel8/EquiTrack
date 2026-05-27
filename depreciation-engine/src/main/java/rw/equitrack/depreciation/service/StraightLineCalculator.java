package rw.equitrack.depreciation.service;

import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.domain.DepreciationMethod;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;

/**
 * Pure straight-line depreciation calculator.
 * Reproducible: identical inputs always produce identical {@link LineResult}.
 */
@Component
public class StraightLineCalculator implements DepreciationCalculator {

	static final int SCALE = 2;
	static final RoundingMode RM = RoundingMode.HALF_EVEN;

	@Override
	public DepreciationMethod method() {
		return DepreciationMethod.STRAIGHT_LINE;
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

		BigDecimal depreciableBase = in.cost().subtract(in.salvageValue());
		BigDecimal monthly = depreciableBase.divide(BigDecimal.valueOf(in.usefulLifeMonths()), SCALE, RM);

		YearMonth asOfYm = YearMonth.from(in.asOf());
		YearMonth inServiceYm = YearMonth.from(in.inServiceDate());
		int rawMonths = (int) java.time.temporal.ChronoUnit.MONTHS.between(inServiceYm, asOfYm) + 1;
		int monthsElapsed = Math.max(0, Math.min(in.usefulLifeMonths(), rawMonths));

		BigDecimal accumulated = monthly.multiply(BigDecimal.valueOf(monthsElapsed)).setScale(SCALE, RM);
		if (accumulated.compareTo(depreciableBase) > 0) accumulated = depreciableBase.setScale(SCALE, RM);

		BigDecimal nbv = in.cost().subtract(accumulated).setScale(SCALE, RM);
		BigDecimal periodDep = monthsElapsed > 0 && monthsElapsed <= in.usefulLifeMonths()
				? monthly : BigDecimal.ZERO.setScale(SCALE, RM);

		LineStatus status = monthsElapsed >= in.usefulLifeMonths() ? LineStatus.FULLY_DEPRECIATED : LineStatus.OK;

		return new LineResult(
				status, null,
				in.cost().setScale(SCALE, RM),
				in.salvageValue().setScale(SCALE, RM),
				in.usefulLifeMonths(),
				in.inServiceDate(),
				monthsElapsed,
				monthly,
				periodDep,
				accumulated,
				nbv,
				null, null, null);
	}
}
