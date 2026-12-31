package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthModuleCurrentUserProvider implements CurrentUserProvider {

	private final CoeScopeGuard coeScopeGuard;

	@Override
	public CurrentUser getCurrentUser() {
		CustomUserDetails principal = coeScopeGuard.getCurrentUser();
		UserRole mappedRole = switch (principal.getRole()) {
			case SUPER_ADMIN -> UserRole.SUPER_ADMIN;
			case SURVEY_ADMIN -> UserRole.SURVEY_ADMIN;
			case COE_ADMIN -> UserRole.COE_ADMIN;
		};
		return new CurrentUser(
			principal.getUserId(),
			mappedRole,
			principal.getCoeId(),
			principal.getEmail()
		);
	}
}
