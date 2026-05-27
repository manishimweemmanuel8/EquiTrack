package rw.equitrack.auth.lifecycle;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.security.RefreshTokenService;
import rw.equitrack.shared.mail.MailMessage;
import rw.equitrack.shared.mail.MailSender;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AccountService {

	private static final long RESET_TOKEN_TTL_HOURS = 2;
	private static final long VERIFY_TOKEN_TTL_HOURS = 48;

	private final AppUserRepository users;
	private final PasswordResetTokenRepository resetTokens;
	private final EmailVerificationTokenRepository verifyTokens;
	private final RefreshTokenService refreshTokens;
	private final PasswordEncoder encoder;
	private final MailSender mail;

	public AccountService(AppUserRepository users,
	                      PasswordResetTokenRepository resetTokens,
	                      EmailVerificationTokenRepository verifyTokens,
	                      RefreshTokenService refreshTokens,
	                      PasswordEncoder encoder,
	                      MailSender mail) {
		this.users = users;
		this.resetTokens = resetTokens;
		this.verifyTokens = verifyTokens;
		this.refreshTokens = refreshTokens;
		this.encoder = encoder;
		this.mail = mail;
	}

	@Transactional
	public void requestPasswordReset(String email) {
		Optional<AppUser> maybe = users.findByEmailIgnoreCase(email);
		if (maybe.isEmpty()) {
			return; // do not reveal whether the email exists
		}
		AppUser user = maybe.get();
		String raw = Tokens.generate();
		Instant now = Instant.now();
		PasswordResetToken t = new PasswordResetToken();
		t.setId(UUID.randomUUID());
		t.setUserId(user.getId());
		t.setTokenHash(Tokens.hash(raw));
		t.setIssuedAt(now);
		t.setExpiresAt(now.plus(RESET_TOKEN_TTL_HOURS, ChronoUnit.HOURS));
		resetTokens.save(t);

		mail.send(MailMessage.of(
				user.getEmail(),
				"Reset your EquiTrack password",
				"password-reset",
				Map.of(
						"displayName", user.getDisplayName(),
						"token", raw,
						"expiresInHours", RESET_TOKEN_TTL_HOURS)));
	}

	@Transactional
	public void resetPassword(String rawToken, String newPassword) {
		PasswordResetToken token = resetTokens.findByTokenHash(Tokens.hash(rawToken))
				.orElseThrow(() -> new IllegalArgumentException("Invalid token"));
		Instant now = Instant.now();
		if (token.getConsumedAt() != null) {
			throw new IllegalArgumentException("Token already used");
		}
		if (token.getExpiresAt().isBefore(now)) {
			throw new IllegalArgumentException("Token expired");
		}
		AppUser user = users.findById(token.getUserId())
				.orElseThrow(() -> new IllegalArgumentException("User not found"));
		user.setPasswordHash(encoder.encode(newPassword));
		user.setFailedLoginCount(0);
		user.setLockedUntil(null);
		users.save(user);
		token.setConsumedAt(now);
		resetTokens.consumeAllForUser(user.getId(), now);
		refreshTokens.revokeAllForUser(user.getId());
	}

	@Transactional
	public void changePassword(UUID userId, String currentPassword, String newPassword) {
		AppUser user = users.findById(userId)
				.orElseThrow(() -> new IllegalArgumentException("User not found"));
		if (user.getPasswordHash() == null || !encoder.matches(currentPassword, user.getPasswordHash())) {
			throw new IllegalArgumentException("Current password incorrect");
		}
		user.setPasswordHash(encoder.encode(newPassword));
		users.save(user);
		refreshTokens.revokeAllForUser(userId);
	}

	@Transactional
	public void requestEmailVerification(UUID userId) {
		AppUser user = users.findById(userId)
				.orElseThrow(() -> new IllegalArgumentException("User not found"));
		if (user.getEmailVerifiedAt() != null) {
			return;
		}
		String raw = Tokens.generate();
		Instant now = Instant.now();
		EmailVerificationToken t = new EmailVerificationToken();
		t.setId(UUID.randomUUID());
		t.setUserId(user.getId());
		t.setTokenHash(Tokens.hash(raw));
		t.setIssuedAt(now);
		t.setExpiresAt(now.plus(VERIFY_TOKEN_TTL_HOURS, ChronoUnit.HOURS));
		verifyTokens.save(t);

		mail.send(MailMessage.of(
				user.getEmail(),
				"Verify your EquiTrack email",
				"email-verification",
				Map.of(
						"displayName", user.getDisplayName(),
						"token", raw,
						"expiresInHours", VERIFY_TOKEN_TTL_HOURS)));
	}

	@Transactional
	public void confirmEmailVerification(String rawToken) {
		EmailVerificationToken token = verifyTokens.findByTokenHash(Tokens.hash(rawToken))
				.orElseThrow(() -> new IllegalArgumentException("Invalid token"));
		Instant now = Instant.now();
		if (token.getConsumedAt() != null) {
			throw new IllegalArgumentException("Token already used");
		}
		if (token.getExpiresAt().isBefore(now)) {
			throw new IllegalArgumentException("Token expired");
		}
		AppUser user = users.findById(token.getUserId())
				.orElseThrow(() -> new IllegalArgumentException("User not found"));
		user.setEmailVerifiedAt(now);
		users.save(user);
		token.setConsumedAt(now);
	}
}
