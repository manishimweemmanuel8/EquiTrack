package rw.equitrack.auth.security;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.equitrack.auth.domain.AppUser;
import rw.equitrack.auth.domain.Role;
import rw.equitrack.auth.domain.UserRoleScope;
import rw.equitrack.auth.repo.AppUserRepository;
import rw.equitrack.auth.repo.RoleRepository;
import rw.equitrack.auth.repo.UserRoleScopeRepository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AppUserDetailsService implements UserDetailsService {

	private final AppUserRepository users;
	private final UserRoleScopeRepository grants;
	private final RoleRepository roles;

	public AppUserDetailsService(AppUserRepository users,
	                             UserRoleScopeRepository grants,
	                             RoleRepository roles) {
		this.users = users;
		this.grants = grants;
		this.roles = roles;
	}

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		AppUser user = users.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
		boolean active = "ACTIVE".equals(user.getStatus());
		boolean unlocked = user.getLockedUntil() == null
				|| user.getLockedUntil().isBefore(Instant.now());
		List<String> roleCodes = roleCodesFor(user.getId());
		return User.builder()
				.username(user.getEmail())
				.password(user.getPasswordHash())
				.authorities(roleCodes.stream()
						.map(c -> new SimpleGrantedAuthority("ROLE_" + c))
						.collect(Collectors.toList()))
				.disabled(!active)
				.accountLocked(!unlocked)
				.build();
	}

	@Transactional(readOnly = true)
	public List<String> roleCodesFor(UUID userId) {
		List<UserRoleScope> userGrants = grants.findByUserId(userId);
		if (userGrants.isEmpty()) {
			return List.of();
		}
		List<UUID> roleIds = userGrants.stream().map(UserRoleScope::getRoleId).distinct().toList();
		Map<UUID, String> byId = roles.findAllById(roleIds).stream()
				.collect(Collectors.toMap(Role::getId, Role::getCode, (a, b) -> a));
		return userGrants.stream()
				.map(g -> byId.get(g.getRoleId()))
				.filter(java.util.Objects::nonNull)
				.distinct()
				.toList();
	}

	@Transactional(readOnly = true)
	public List<String> scopeRootsFor(UUID userId) {
		return grants.findByUserId(userId).stream()
				.map(UserRoleScope::getScopeRoot)
				.collect(Collectors.toList());
	}

}
