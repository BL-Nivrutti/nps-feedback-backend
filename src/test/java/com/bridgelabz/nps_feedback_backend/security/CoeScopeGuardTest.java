package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CoeScopeGuardTest {

    private final CoeScopeGuard coeScopeGuard = new CoeScopeGuard();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Role role, Long coeId) {
        CustomUserDetails principal = new CustomUserDetails(
                1L,
                "admin@nps.edu",
                null,
                role,
                coeId,
                true
        );
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void superAdminIsRestrictedToSuperAdminOnlyActions() {
        authenticateAs(Role.SUPER_ADMIN, null);

        assertThat(coeScopeGuard.isSuperAdmin()).isTrue();
        assertThat(coeScopeGuard.isSurveyAdmin()).isFalse();
        assertThatCode(coeScopeGuard::assertSuperAdmin).doesNotThrowAnyException();
        assertThatThrownBy(() -> coeScopeGuard.resolveEffectiveCoeId(null))
                .isInstanceOf(ForbiddenAccessException.class);
        assertThatThrownBy(() -> coeScopeGuard.assertCanAccessCoe(104L))
                .isInstanceOf(ForbiddenAccessException.class);
        assertThatThrownBy(coeScopeGuard::assertSurveyAdmin)
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void coeAdminForcesOwnCoeWhenFilterOmittedOrMatching() {
        authenticateAs(Role.COE_ADMIN, 104L);

        assertThat(coeScopeGuard.isSuperAdmin()).isFalse();
        assertThat(coeScopeGuard.isSurveyAdmin()).isFalse();
        assertThat(coeScopeGuard.resolveEffectiveCoeId(null)).isEqualTo(104L);
        assertThat(coeScopeGuard.resolveEffectiveCoeId(104L)).isEqualTo(104L);
        assertThatCode(() -> coeScopeGuard.assertCanAccessCoe(104L)).doesNotThrowAnyException();
        assertThatThrownBy(coeScopeGuard::assertSurveyAdmin)
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void coeAdminBlockedWithForbiddenOnCrossCoeAccess() {
        authenticateAs(Role.COE_ADMIN, 104L);

        assertThatThrownBy(() -> coeScopeGuard.resolveEffectiveCoeId(105L))
                .isInstanceOf(ForbiddenAccessException.class);

        assertThatThrownBy(() -> coeScopeGuard.assertCanAccessCoe(105L))
                .isInstanceOf(ForbiddenAccessException.class);

        assertThatThrownBy(() -> coeScopeGuard.assertCanAccessCoe(null))
                .isInstanceOf(ForbiddenAccessException.class);

        assertThatThrownBy(coeScopeGuard::assertSuperAdmin)
                .isInstanceOf(ForbiddenAccessException.class);
        assertThatThrownBy(coeScopeGuard::assertSurveyAdmin)
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void surveyAdminHasGlobalSurveyAccessButIsBlockedFromSuperAdminOnlyActions() {
        authenticateAs(Role.SURVEY_ADMIN, null);

        assertThat(coeScopeGuard.isSuperAdmin()).isFalse();
        assertThat(coeScopeGuard.isSurveyAdmin()).isTrue();
        assertThat(coeScopeGuard.resolveEffectiveCoeId(null)).isNull();
        assertThat(coeScopeGuard.resolveEffectiveCoeId(104L)).isEqualTo(104L);
        assertThatCode(() -> coeScopeGuard.assertCanAccessCoe(999L)).doesNotThrowAnyException();
        assertThatCode(coeScopeGuard::assertSurveyAdmin).doesNotThrowAnyException();
        assertThatThrownBy(coeScopeGuard::assertSuperAdmin)
                .isInstanceOf(ForbiddenAccessException.class);
    }
}
