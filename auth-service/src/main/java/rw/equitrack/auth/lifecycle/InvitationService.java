package rw.equitrack.auth.lifecycle;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.domain.Role;
import rw.equitrack.auth.domain.UserRoleScope;
import rw.equitrack.auth.events.AuthEventPublisher;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.repo.RoleRepository;
import rw.equitrack.auth.repo.UserRoleScopeRepository;
import rw.equitrack.shared.mail.MailMessage;
import rw.equitrack.shared.mail.MailSender;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class InvitationService {

	private static final long INVITE_TTL_DAYS = 7;

	private final InvitationRepository invitations;
	private final AppUserRepository users;
	private final RoleRepository roles;
	private final UserRoleScopeRepository grants;
	private final MailSender mail;
	private final PasswordEncoder encoder;
	private final AppProperties app;
	private final AuthEventPublisher events;

	public InvitationService(InvitationRepository invitations,
	                         AppUserRepository users,
	                         RoleRepository roles,
	                         UserRoleScopeRepository grants,
	                         MailSender mail,
	                         PasswordEncoder encoder,
	                         AppProperties app,
	                         AuthEventPublisher events) {
		this.invitations = invitations;
		this.users = users;
		this.roles = roles;
		this.grants = grants;
		this.mail = mail;
		this.encoder = encoder;
		this.app = app;
		this.events = events;
	}

	public record Created(Invitation invitation, String acceptUrl) { }

	@Transactional
	public Created create(UUID tenantId, UUID invitedBy, String email, String displayName,
	                      UUID roleId, String scopeRoot) {
		Role role = roles.findById(roleId)
				.orElseThrow(() -> new IllegalArgumentException("Role not found"));
		if (!role.getTenantId().equals(tenantId)) {
			throw new IllegalArgumentException("Role does not belong to tenant");
		}
		users.findByEmailIgnoreCase(email).ifPresent(u -> {
			throw new IllegalArgumentException("Email already registered");
		});
		String raw = Tokens.generate();
		Instant now = Instant.now();
		Invitation inv = new Invitation();
		inv.setId(UUID.randomUUID());
		inv.setTenantId(tenantId);
		inv.setEmail(email);
		inv.setDisplayName(displayName);
		inv.setRoleId(roleId);
		inv.setScopeRoot(scopeRoot);
		inv.setTokenHash(Tokens.hash(raw));
		inv.setInvitedBy(invitedBy);
		inv.setIssuedAt(now);
		inv.setExpiresAt(now.plus(INVITE_TTL_DAYS, ChronoUnit.DAYS));
		invitations.save(inv);

		String acceptUrl = app.baseUrlOrDefault() + "/accept-invite/" + URLEncoder.encode(raw, StandardCharsets.UTF_8);
		mail.send(MailMessage.of(
				email,
				"You're invited to EquiTrack",
				"invitation",
				Map.of(
						"displayName", displayName,
						"acceptUrl", acceptUrl,
						"expiresInDays", INVITE_TTL_DAYS)));
		return new Created(inv, acceptUrl);
	}

	public List<Invitation> listForTenant(UUID tenantId) {
		return invitations.findByTenantIdOrderByIssuedAtDesc(tenantId);
	}

	@Transactional
	public void revoke(UUID invitationId, UUID tenantId) {
		Invitation inv = invitations.findById(invitationId)
				.orElseThrow(() -> new IllegalArgumentException("Invitation not found"));
		if (!inv.getTenantId().equals(tenantId)) {
			throw new IllegalArgumentException("Wrong tenant");
		}
		if (inv.getAcceptedAt() != null) {
			throw new IllegalArgumentException("Already accepted");
		}
		inv.setRevokedAt(Instant.now());
	}

	@Transactional
	public AppUser accept(String rawToken, String password) {
		Invitation inv = invitations.findByTokenHash(Tokens.hash(rawToken))
				.orElseThrow(() -> new IllegalArgumentException("Invalid invitation token"));
		Instant now = Instant.now();
		if (inv.getAcceptedAt() != null) {
			throw new IllegalArgumentException("Invitation already accepted");
		}
		if (inv.getRevokedAt() != null) {
			throw new IllegalArgumentException("Invitation revoked");
		}
		if (inv.getExpiresAt().isBefore(now)) {
			throw new IllegalArgumentException("Invitation expired");
		}
		users.findByEmailIgnoreCase(inv.getEmail()).ifPresent(u -> {
			throw new IllegalArgumentException("Email already registered");
		});

		AppUser user = new AppUser();
		user.setTenantId(inv.getTenantId());
		user.setEmail(inv.getEmail());
		user.setDisplayName(inv.getDisplayName());
		user.setPasswordHash(encoder.encode(password));
		user.setEmailVerifiedAt(now);
		AppUser saved = users.save(user);

		UserRoleScope g = new UserRoleScope();
		g.setTenantId(inv.getTenantId());
		g.setUserId(saved.getId());
		g.setRoleId(inv.getRoleId());
		g.setScopeRoot(inv.getScopeRoot());
		grants.save(g);

		inv.setAcceptedAt(now);
		inv.setAcceptedUserId(saved.getId());

		events.userProvisioned(saved.getTenantId(), saved.getId(), saved.getEmail());
		events.grantChanged(saved.getTenantId(), saved.getId(), inv.getRoleId(), inv.getScopeRoot());
		return saved;
	}
}
