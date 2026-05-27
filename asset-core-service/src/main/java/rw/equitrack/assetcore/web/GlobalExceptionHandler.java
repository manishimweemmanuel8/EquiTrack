package rw.equitrack.assetcore.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import rw.equitrack.assetcore.service.AssetNotFoundException;
import rw.equitrack.assetcore.service.CustodyNotTransferableException;
import rw.equitrack.assetcore.service.IllegalLifecycleTransitionException;
import rw.equitrack.assetcore.service.MissingPictureException;
import rw.equitrack.assetcore.service.OrgNodeNotFoundException;
import rw.equitrack.assetcore.service.SchemaValidationException;
import rw.equitrack.assetcore.service.TemplateNotFoundException;
import rw.equitrack.assetcore.service.TransferNotAcceptableException;
import rw.equitrack.assetcore.service.TransferNotFoundException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(SchemaValidationException.class)
	public ResponseEntity<Map<String, Object>> schema(SchemaValidationException e) {
		return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
				.body(Map.of("message", "schema validation failed",
						"violations", e.getViolations()));
	}

	@ExceptionHandler(OrgNodeNotFoundException.class)
	public ResponseEntity<Map<String, String>> orgNode(OrgNodeNotFoundException e) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(MissingPictureException.class)
	public ResponseEntity<Map<String, String>> missingPicture(MissingPictureException e) {
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(TemplateNotFoundException.class)
	public ResponseEntity<Map<String, String>> template(TemplateNotFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(AssetNotFoundException.class)
	public ResponseEntity<Map<String, String>> assetNotFound(AssetNotFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(IllegalLifecycleTransitionException.class)
	public ResponseEntity<Map<String, Object>> illegalTransition(IllegalLifecycleTransitionException e) {
		return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
				"message", e.getMessage(),
				"from", e.getFrom() == null ? null : e.getFrom().name(),
				"to", e.getTo().name()));
	}

	@ExceptionHandler(CustodyNotTransferableException.class)
	public ResponseEntity<Map<String, String>> custodyNotTransferable(CustodyNotTransferableException e) {
		return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(TransferNotFoundException.class)
	public ResponseEntity<Map<String, String>> transferNotFound(TransferNotFoundException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(TransferNotAcceptableException.class)
	public ResponseEntity<Map<String, String>> transferNotAcceptable(TransferNotAcceptableException e) {
		return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
	}
}
