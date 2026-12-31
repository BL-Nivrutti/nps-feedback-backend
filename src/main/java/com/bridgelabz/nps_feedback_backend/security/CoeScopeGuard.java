package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.exception.InvalidCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CoeScopeGuard {

    public CustomUserDetails getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails principal)) {
            throw new InvalidCredentialsException("Authentication required");
        }
        return principal;
    }

    public boolean isSuperAdmin() {
        return getCurrentUser().getRole() == Role.SUPER_ADMIN;
    }

    public boolean isSurveyAdmin() {
        return getCurrentUser().getRole() == Role.SURVEY_ADMIN;
    }

    public boolean hasGlobalAccess() {
        Role role = getCurrentUser().getRole();
        return role == Role.SUPER_ADMIN || role == Role.SURVEY_ADMIN;
    }

    /**
     * Resolves the effective CoE ID for query filtering:
     * - SUPER_ADMIN / SURVEY_ADMIN: returns requestedCoeId (null means all CoEs).
     * - COE_ADMIN: always forces their own CoE ID; throws 403 if requesting another CoE.
     */
    public Long resolveEffectiveCoeId(Long requestedCoeId) {
        CustomUserDetails user = getCurrentUser();
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SURVEY_ADMIN) {
            return requestedCoeId;
        }
        Long ownCoeId = requireOwnCoeId(user);
        if (requestedCoeId != null && !requestedCoeId.equals(ownCoeId)) {
            throw new ForbiddenAccessException("Access denied for requested CoE");
        }
        return ownCoeId;
    }

    /**
     * Verifies the current admin can access/mutate a resource belonging to resourceCoeId.
     * SUPER_ADMIN and SURVEY_ADMIN have global access across all CoEs.
     */
    public void assertCanAccessCoe(Long resourceCoeId) {
        CustomUserDetails user = getCurrentUser();
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.SURVEY_ADMIN) {
            return;
        }
        Long ownCoeId = requireOwnCoeId(user);
        if (resourceCoeId == null || !resourceCoeId.equals(ownCoeId)) {
            throw new ForbiddenAccessException("Access denied for this CoE resource");
        }
    }

    public void assertSuperAdmin() {
        if (!isSuperAdmin()) {
            throw new ForbiddenAccessException("Only Super Admin can perform this action");
        }
    }

    public void assertCanManageSurveyAssignments() {
        if (!hasGlobalAccess()) {
            throw new ForbiddenAccessException("Only Super Admin or Survey Admin can perform this action");
        }
    }

    private Long requireOwnCoeId(CustomUserDetails user) {
        if (user.getCoeId() == null) {
            throw new ForbiddenAccessException("CoE Admin account is not linked to any CoE");
        }
        return user.getCoeId();
    }
}
