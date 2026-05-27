package rw.equitrack.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import rw.equitrack.auth.audit.AuditTrail;
import rw.equitrack.auth.lifecycle.AccountService;
import rw.equitrack.auth.web.dto.AccountDtos.ChangePasswordRequest;
import rw.equitrack.auth.web.dto.AccountDtos.ForgotPasswordRequest;
import rw.equitrack.auth.web.dto.AccountDtos.ResetPasswordRequest;
import rw.equitrack.auth.web.dto.AccountDtos.VerifyEmailConfirmRequest;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/account")
public class AccountController {

	private final AccountService accounts;
	private final AuditTrail audit;

	public AccountController(AccountService accounts, AuditTrail audit) {
		this.accounts = accounts;
		this.audit = audit;
	}

	@PostMapping("/password/forgot")
	public ResponseEntity<Void> forgot(@Valid @RequestBody ForgotPasswordRequest req) {
		accounts.requestPasswordReset(req.email());
		audit.record("account.password.forgot", "email", req.email(), Map.of());
		return ResponseEntity.accepted().build();
	}

	@PostMapping("/password/reset")
	public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest req) {
		try {
			accounts.resetPassword(req.token(), req.newPassword());
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
		audit.record("account.password.reset", "token", null, Map.of());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/password/change")
	public ResponseEntity<Void> change(@AuthenticationPrincipal Jwt jwt,
	                                   @Valid @RequestBody ChangePasswordRequest req) {
		if (jwt == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		UUID userId = UUID.fromString(jwt.getSubject());
		try {
			accounts.changePassword(userId, req.currentPassword(), req.newPassword());
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
		audit.record("account.password.change", "user", userId.toString(), Map.of());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/email/verify/request")
	public ResponseEntity<Void> requestVerification(@AuthenticationPrincipal Jwt jwt) {
		if (jwt == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		accounts.requestEmailVerification(UUID.fromString(jwt.getSubject()));
		return ResponseEntity.accepted().build();
	}

	@PostMapping("/email/verify/confirm")
	public ResponseEntity<Void> confirmVerification(@Valid @RequestBody VerifyEmailConfirmRequest req) {
		try {
			accounts.confirmEmailVerification(req.token());
		} catch (IllegalArgumentException e) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
		}
		audit.record("account.email.verify", "token", null, Map.of());
		return ResponseEntity.noContent().build();
	}
}
