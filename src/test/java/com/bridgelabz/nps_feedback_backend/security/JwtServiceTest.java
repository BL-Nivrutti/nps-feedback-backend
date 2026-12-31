package com.bridgelabz.nps_feedback_backend.security;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret("unit-test-jwt-secret-key-with-at-least-32-bytes");
        props.setAccessTokenExpirationMs(900_000L);
        jwtService = new JwtService(props);
    }

    @Test
    void generatesAndParsesCoeAdminTokenWithCoeId() {
        AppUser user = AppUser.builder()
                .userId(2L)
                .name("Anita Joshi")
                .email("anita@pccoe.edu")
                .role(Role.COE_ADMIN)
                .coeId(104L)
                .isActive(true)
                .build();

        String token = jwtService.generateAccessToken(user, 19L);
        assertThat(jwtService.isTokenValid(token)).isTrue();

        Claims claims = jwtService.parseClaims(token);
        CustomUserDetails principal = jwtService.extractPrincipal(claims);
        assertThat(principal.getUserId()).isEqualTo(2L);
        assertThat(principal.getEmail()).isEqualTo("anita@pccoe.edu");
        assertThat(principal.getRole()).isEqualTo(Role.COE_ADMIN);
        assertThat(principal.getCoeId()).isEqualTo(104L);
    }

    @Test
    void generatesSuperAdminTokenWithNullCoeId() {
        AppUser user = AppUser.builder()
                .userId(1L)
                .name("Super Admin")
                .email("superadmin@nps.edu")
                .role(Role.SUPER_ADMIN)
                .coeId(null)
                .isActive(true)
                .build();

        String token = jwtService.generateAccessToken(user, 19L);
        CustomUserDetails principal = jwtService.extractPrincipal(jwtService.parseClaims(token));
        assertThat(principal.getRole()).isEqualTo(Role.SUPER_ADMIN);
        assertThat(principal.getCoeId()).isNull();
    }

    @Test
    void rejectsTamperedToken() {
        assertThat(jwtService.isTokenValid("invalid.jwt.token")).isFalse();
    }
}
