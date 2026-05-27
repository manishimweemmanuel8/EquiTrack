package rw.equitrack.depreciation.service;

import org.springframework.stereotype.Component;
import rw.equitrack.depreciation.domain.DepreciationMethod;
import rw.equitrack.depreciation.domain.LineStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Units-of-production depreciation.
 * periodDep = (cost - salvage) * unitsThisPeriod / totalExpectedUnits.
 * Accumulated capped at depreciable base.
 *
 * priorAccumulated is required (defaults to zero) so cumulative caps apply.
 */
@Component
public class UnitsOfProductionCalculator implements DepreciationCalculator {

	private static final int SCALE = StraightLineCalculator.SCALE;
	private static final RoundingMode RM = StraightLineCalculator.RM;

	@Override
	public DepreciationMethod method() {
		return DepreciationMethod.UNITS_OF_PRODUCTION;
	}

	@Override
	public LineResult calculate(CalculationInputs in) {
		if (in.cost() == null || in.salvageValue() == null || in.inServiceDate() == null || in.asOf() == null) {
			return LineResult.missing("missing required input(s)");
		}
		if (in.totalExpectedUnits() == null || in.totalExpectedUnits().signum() <= 0) {
			return LineResult.missing("totalExpectedUnits must be > 0");
		}
		if (in.unitsProducedThisPeriod() == null) {
			return LineResult.missing("unitsProducedThisPeriod required for UoP");
		}
		if (in.cost().signum() < 0 || in.salvageValue().signum() < 0) return LineResult.missing("negative cost/salvage");
		if (in.salvageValue().compareTo(in.cost()) > 0) return LineResult.missing("salvage exceeds cost");

		BigDecimal depreciableBase = in.cost().subtract(in.salvageValue());
		BigDecimal perUnit = depreciableBase.divide(in.totalExpectedUnits(), 8, RM);
		BigDecimal periodDep = perUnit.multiply(in.unitsProducedThisPeriod()).setScale(SCALE, RM);
		if (periodDep.signum() < 0) periodDep = BigDecimal.ZERO.setScale(SCALE, RM);

		BigDecimal prior = in.priorAccumulated() == null ? BigDecimal.ZERO : in.priorAccumulated();
		BigDecimal accumulated = prior.add(periodDep);
		if (accumulated.compareTo(depreciableBase) > 0) {
			periodDep = depreciableBase.subtract(prior).max(BigDecimal.ZERO.setScale(SCALE, RM));
			accumulated = depreciableBase.setScale(SCALE, RM);
		}
		BigDecimal nbv = in.cost().subtract(accumulated).setScale(SCALE, RM);
		LineStatus status = accumulated.compareTo(depreciableBase) >= 0
				? LineStatus.FULLY_DEPRECIATED : LineStatus.OK;

		return new LineResult(
				status, null,
				in.cost().setScale(SCALE, RM),
				in.salvageValue().setScale(SCALE, RM),
				in.usefulLifeMonths(),
				in.inServiceDate(),
				null,
				null,
				periodDep.setScale(SCALE, RM),
				accumulated.setScale(SCALE, RM),
				nbv,
				in.unitsProducedThisPeriod(),
				in.totalExpectedUnits(),
				null);
	}
}
