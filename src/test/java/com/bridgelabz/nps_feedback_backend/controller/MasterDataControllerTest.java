package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.client.MasterDataClient;
import com.bridgelabz.nps_feedback_backend.dto.MasterDataDto.CoeDto;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.ForbiddenAccessException;
import com.bridgelabz.nps_feedback_backend.security.CoeScopeGuard;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MasterDataControllerTest {
    private final MasterDataClient client = mock(MasterDataClient.class);
    private final MasterDataController controller = new MasterDataController(client, new CoeScopeGuard());
    private final CoeDto first = new CoeDto(1L, "A", "Campus A", null, null);
    private final CoeDto second = new CoeDto(2L, "B", "Campus B", null, null);

    private void signIn(Role role, Long coeId) {
        var user = new CustomUserDetails(1L, "admin@example.org", "", role, coeId, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        when(client.getCoes()).thenReturn(List.of(first, second));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void superAdminCanListCoesForAccountManagementButCannotListLabs() {
        signIn(Role.SUPER_ADMIN, null);
        assertThat(controller.getCoes().getBody().getData()).containsExactly(first, second);
        assertThatThrownBy(() -> controller.getLabs(null, null, null, null))
                .isInstanceOf(ForbiddenAccessException.class);
    }

    @Test
    void coeAdminStillSeesOnlyAssignedCoe() {
        signIn(Role.COE_ADMIN, 2L);
        assertThat(controller.getCoes().getBody().getData()).containsExactly(second);
    }

    @Test
    void surveyAdminStillSeesAllCoes() {
        signIn(Role.SURVEY_ADMIN, null);
        assertThat(controller.getCoes().getBody().getData()).containsExactly(first, second);
    }
}
