package rw.equitrack.assetcore.service;

import java.util.List;

public class SchemaValidationException extends RuntimeException {
	private final List<String> violations;

	public SchemaValidationException(List<String> violations) {
		super("Schema validation failed: " + violations);
		this.violations = List.copyOf(violations);
	}

	public List<String> getViolations() {
		return violations;
	}
}
