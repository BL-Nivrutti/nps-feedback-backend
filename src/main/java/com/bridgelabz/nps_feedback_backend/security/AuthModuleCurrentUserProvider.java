package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Bridges the Auth module's {@link CoeScopeGuard} ({@link CustomUserDetails})
 * into the Question Bank module's {@link CurrentUserProvider} contract.
 */
@Component
@RequiredArgsConstructor
public class AuthModuleCurrentUserProvider implements CurrentUserProvider {

	private final CoeScopeGuard coeScopeGuard;

	@Override
	public CurrentUser getCurrentUser() {
		CustomUserDetails principal = coeScopeGuard.getCurrentUser();
		UserRole mappedRole = principal.getRole() == Role.SUPER_ADMIN
			? UserRole.SUPER_ADMIN
			: UserRole.COE_ADMIN;
		return new CurrentUser(
			principal.getUserId(),
			mappedRole,
			principal.getCoeId(),
			principal.getEmail()
		);
	}
}
