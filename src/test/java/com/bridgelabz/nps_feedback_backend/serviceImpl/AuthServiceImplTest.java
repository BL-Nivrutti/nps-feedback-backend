package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.Coe;
import com.bridgelabz.nps_feedback_backend.entity.RefreshToken;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.InvalidCredentialsException;
import com.bridgelabz.nps_feedback_backend.mapper.AuthMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import com.bridgelabz.nps_feedback_backend.security.JwtService;
import com.bridgelabz.nps_feedback_backend.service.AuthService;
import com.bridgelabz.nps_feedback_backend.util.TokenHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private JwtService jwtService;
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("unit-test-jwt-secret-key-with-at-least-32-bytes");
        jwtProperties.setAccessTokenExpirationMs(900_000L);
        jwtProperties.setRefreshTokenExpirationMs(604_800_000L);

        jwtService = new JwtService(jwtProperties);
        authService = new AuthServiceImpl(
                appUserRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                jwtProperties,
                new AuthMapper()
        );
    }

    @Test
    void loginSucceedsAndStoresHashedRefreshToken() {
        Coe coe = Coe.builder().coeId(104L).code("PCCOE").name("PCCOE").build();
        AppUser user = AppUser.builder()
                .userId(2L)
                .name("Anita Joshi")
                .email("anita@pccoe.edu")
                .passwordHash(passwordEncoder.encode("Secret#123"))
                .role(Role.COE_ADMIN)
                .coe(coe)
                .isActive(true)
                .build();

        when(appUserRepository.findByEmailIgnoreCase("anita@pccoe.edu")).thenReturn(Optional.of(user));

        AuthService.LoginResult result = authService.login(new LoginRequest("  Anita@pccoe.edu ", "Secret#123"));

        assertThat(result.response().getTokenType()).isEqualTo("Bearer");
        assertThat(result.response().getExpiresIn()).isEqualTo(900L);
        assertThat(jwtService.isTokenValid(result.response().getAccessToken())).isTrue();
        assertThat(result.response().getUser().getCoeId()).isEqualTo(104L);
        assertThat(result.refreshToken()).isNotBlank();

        ArgumentCaptor<RefreshToken> tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(tokenCaptor.capture());
        RefreshToken savedToken = tokenCaptor.getValue();
        assertThat(savedToken.getTokenHash()).isEqualTo(TokenHashUtil.sha256Hex(result.refreshToken()));
        assertThat(savedToken.getTokenHash()).isNotEqualTo(result.refreshToken());
        assertThat(savedToken.getRevoked()).isFalse();
    }

    @Test
    void loginFailsWithGenericErrorWhenEmailUnknown() {
        when(appUserRepository.findByEmailIgnoreCase("missing@nps.edu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing@nps.edu", "Secret#123")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthConstants.INVALID_CREDENTIALS_MSG);

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void loginFailsWithGenericErrorWhenPasswordWrong() {
        AppUser user = AppUser.builder()
                .userId(1L)
                .email("superadmin@nps.edu")
                .passwordHash(passwordEncoder.encode("Correct#123"))
                .role(Role.SUPER_ADMIN)
                .isActive(true)
                .build();

        when(appUserRepository.findByEmailIgnoreCase("superadmin@nps.edu")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("superadmin@nps.edu", "Wrong#123")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthConstants.INVALID_CREDENTIALS_MSG);

        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void loginFailsWithGenericErrorWhenUserInactive() {
        AppUser user = AppUser.builder()
                .userId(3L)
                .email("inactive@nps.edu")
                .passwordHash(passwordEncoder.encode("Correct#123"))
                .role(Role.COE_ADMIN)
                .isActive(false)
                .build();

        when(appUserRepository.findByEmailIgnoreCase("inactive@nps.edu")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("inactive@nps.edu", "Correct#123")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthConstants.INVALID_CREDENTIALS_MSG);

        verify(refreshTokenRepository, never()).save(any());
    }
}
