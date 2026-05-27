package rw.equitrack.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.equitrack.shared.domain.TenantAwareEntity;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "app_user", schema = "auth")
public class AppUser extends TenantAwareEntity {

	@Column(nullable = false, length = 320)
	private String email;

	@Column(name = "display_name", nullable = false)
	private String displayName;

	@Column(name = "password_hash", length = 100)
	private String passwordHash;

	@Column(name = "external_sub", length = 255, unique = true)
	private String externalSub;

	@Column(nullable = false, length = 32)
	private String status = "ACTIVE";

	@Column(name = "failed_login_count", nullable = false)
	private int failedLoginCount = 0;

	@Column(name = "locked_until")
	private Instant lockedUntil;

	@Column(name = "email_verified_at")
	private Instant emailVerifiedAt;

	@Column(name = "mfa_enabled", nullable = false)
	private boolean mfaEnabled = false;
}
