package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SessionFilterTest {
    @Test
    void logoutBlocksAnUnexpiredJwtButTheOtherLoginIsStillActive() throws Exception {
        var props = new JwtProperties();
        props.setSecret("unit-test-jwt-secret-key-with-at-least-32-bytes");
        props.setAccessTokenExpirationMs(900000L);
        var jwt = new JwtService(props);
        var repo = mock(RefreshTokenRepository.class);
        var filter = new JwtAuthenticationFilter(jwt, repo);
        var user = AppUser.builder().userId(8L).role(Role.COE_ADMIN).coeId(101L).build();
        String first = jwt.generateAccessToken(user, 10L);
        String second = jwt.generateAccessToken(user, 20L);
        when(repo.countActiveLogin(eq(10L), eq(8L), eq(Role.COE_ADMIN), eq(101L), any()))
                .thenReturn(1L, 0L);
        when(repo.countActiveLogin(eq(20L), eq(8L), eq(Role.COE_ADMIN), eq(101L), any()))
                .thenReturn(1L, 0L);
        check(filter, first, 10L);
        check(filter, first, null);
        assertThat(jwt.isTokenValid(first)).isTrue();
        check(filter, second, 20L);
        check(filter, second, null);
    }

    private void check(JwtAuthenticationFilter filter, String jwt, Long expectedId) throws Exception {
        var req = new MockHttpServletRequest("GET", "/forms");
        req.addHeader("Authorization", "Bearer " + jwt);
        var chain = new org.springframework.mock.web.MockFilterChain();
        try {
            filter.doFilter(req, new MockHttpServletResponse(), chain);
            assertThat(chain.getRequest()).isNotNull();
            assertThat(req.getAttribute(JwtAuthenticationFilter.LOGIN_ID)).isEqualTo(expectedId);
            assertThat(SecurityContextHolder.getContext().getAuthentication() != null).isEqualTo(expectedId != null);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
