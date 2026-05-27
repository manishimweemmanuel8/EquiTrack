package rw.equitrack.depreciation.service;

import rw.equitrack.depreciation.domain.DepreciationMethod;

public interface DepreciationCalculator {
	DepreciationMethod method();
	LineResult calculate(CalculationInputs inputs);
}
