package rw.equitrack.shared.web;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public record ErrorResponse(
		String code,
		String message,
		String path,
		OffsetDateTime timestamp,
		List<FieldError> fieldErrors,
		Map<String, Object> details) {

	public static ErrorResponse of(String code, String message, String path) {
		return new ErrorResponse(code, message, path, OffsetDateTime.now(), List.of(), Map.of());
	}

	public static ErrorResponse validation(String message, String path, List<FieldError> fieldErrors) {
		return new ErrorResponse("validation_error", message, path, OffsetDateTime.now(), fieldErrors, Map.of());
	}

	public record FieldError(String field, String message) {
	}
}
