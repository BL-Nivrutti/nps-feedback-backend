package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.enums.UserRole;

/**
 * Authenticated admin context required by Question Bank authorization checks.
 */
public record CurrentUser(Long userId, UserRole role, Long coeId, String email) {

	public boolean isSuperAdmin() {
		return role == UserRole.SUPER_ADMIN;
	}

	public boolean isSurveyAdmin() {
		return role == UserRole.SURVEY_ADMIN;
	}

	public boolean hasGlobalAccess() {
		return role == UserRole.SUPER_ADMIN || role == UserRole.SURVEY_ADMIN;
	}

	public boolean canAccessQuestionBanks() {
		return role == UserRole.SURVEY_ADMIN || role == UserRole.COE_ADMIN;
	}

	public boolean canAccessCoe(Long targetCoeId) {
		if (role == UserRole.SURVEY_ADMIN) {
			return true;
		}
		if (role == UserRole.SUPER_ADMIN) {
			return false;
		}
		return coeId != null && coeId.equals(targetCoeId);
	}
}
