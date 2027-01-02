package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.dto.ForgotPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.dto.ResetPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.PasswordResetToken;
import com.bridgelabz.nps_feedback_backend.entity.RefreshToken;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import com.bridgelabz.nps_feedback_backend.exception.BadRequestException;
import com.bridgelabz.nps_feedback_backend.exception.InvalidCredentialsException;
import com.bridgelabz.nps_feedback_backend.exception.TooManyRequestsException;
import com.bridgelabz.nps_feedback_backend.mapper.AuthMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.PasswordResetTokenRepository;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import com.bridgelabz.nps_feedback_backend.security.JwtService;
import com.bridgelabz.nps_feedback_backend.service.AuthService;
import com.bridgelabz.nps_feedback_backend.service.EmailService;
import com.bridgelabz.nps_feedback_backend.service.LoginAuditService;
import com.bridgelabz.nps_feedback_backend.util.TokenHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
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

    @Mock
    private LoginAuditService loginAuditService;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private EmailService emailService;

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
                new AuthMapper(),
                loginAuditService,
                passwordResetTokenRepository,
                emailService
        );
    }

    @Test
    void loginSucceedsAndStoresHashedRefreshToken() {
        AppUser user = AppUser.builder()
                .userId(2L)
                .name("Anita Joshi")
                .email("anita@pccoe.edu")
                .passwordHash(passwordEncoder.encode("Secret#123"))
                .role(Role.COE_ADMIN)
                .coeId(104L)
                .isActive(true)
                .build();

        when(appUserRepository.findForLogin("anita@pccoe.edu")).thenReturn(Optional.of(user));

        when(refreshTokenRepository.save(any())).thenAnswer(inv -> {
            RefreshToken token = inv.getArgument(0);
            token.setTokenId(42L);
            return token;
        });
        AuthService.LoginResult result = authService.login(new LoginRequest("  Anita@pccoe.edu ", "Secret#123"), "127.0.0.1");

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
        assertThat(jwtService.parseClaims(result.response().getAccessToken()).get("tokenId", Long.class)).isEqualTo(42L);
        assertThat(savedToken.getRevoked()).isFalse();
        verify(loginAuditService).recordSuccess("anita@pccoe.edu", "127.0.0.1");
    }

    @Test
    void loginFailsWithGenericErrorWhenEmailUnknown() {
        when(appUserRepository.findForLogin("missing@nps.edu")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("missing@nps.edu", "Secret#123"), "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthConstants.INVALID_CREDENTIALS_MSG);

        verify(refreshTokenRepository, never()).save(any());
        verify(loginAuditService).recordFailure("missing@nps.edu", "127.0.0.1", AuthConstants.FAILURE_REASON_INVALID_CREDENTIALS);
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

        when(appUserRepository.findForLogin("superadmin@nps.edu")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("superadmin@nps.edu", "Wrong#123"), "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthConstants.INVALID_CREDENTIALS_MSG);

        verify(refreshTokenRepository, never()).save(any());
        verify(loginAuditService).recordFailure("superadmin@nps.edu", "127.0.0.1", AuthConstants.FAILURE_REASON_INVALID_CREDENTIALS);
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

        when(appUserRepository.findForLogin("inactive@nps.edu")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("inactive@nps.edu", "Correct#123"), "127.0.0.1"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(AuthConstants.INVALID_CREDENTIALS_MSG);

        verify(refreshTokenRepository, never()).save(any());
        verify(loginAuditService).recordFailure("inactive@nps.edu", "127.0.0.1", AuthConstants.FAILURE_REASON_ACCOUNT_INACTIVE);
    }

    @Test
    void loginThrowsTooManyRequestsWhenRateLimited() {
        when(loginAuditService.isRateLimited("locked@nps.edu", "10.0.0.5")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("locked@nps.edu", "Secret#123"), "10.0.0.5"))
                .isInstanceOf(TooManyRequestsException.class)
                .hasMessage(AuthConstants.TOO_MANY_LOGIN_ATTEMPTS_MSG);

        verify(appUserRepository, never()).findForLogin(any());
        verify(refreshTokenRepository, never()).save(any());
        verify(loginAuditService).recordFailure("locked@nps.edu", "10.0.0.5", AuthConstants.FAILURE_REASON_RATE_LIMITED);
    }

    @Test
    void refreshRotatesTokenAndReturnsNewAccessToken() {
        AppUser user = AppUser.builder()
                .userId(1L)
                .name("Super Admin")
                .email("superadmin@nps.edu")
                .role(Role.SUPER_ADMIN)
                .isActive(true)
                .build();
        String rawOld = "old-raw-token";
        RefreshToken existing = RefreshToken.builder()
                .tokenId(10L)
                .user(user)
                .tokenHash(TokenHashUtil.sha256Hex(rawOld))
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenHash(TokenHashUtil.sha256Hex(rawOld)))
                .thenReturn(Optional.of(existing));

        AuthService.LoginResult result = authService.refresh(rawOld);

        assertThat(existing.getRevoked()).isFalse();
        assertThat(existing.getTokenHash()).isEqualTo(TokenHashUtil.sha256Hex(result.refreshToken()));
        assertThat(jwtService.parseClaims(result.response().getAccessToken()).get("tokenId", Long.class)).isEqualTo(10L);
        assertThat(result.refreshToken()).isNotEqualTo(rawOld);
        assertThat(jwtService.isTokenValid(result.response().getAccessToken())).isTrue();
        var order = org.mockito.Mockito.inOrder(refreshTokenRepository);
        order.verify(refreshTokenRepository).saveAndFlush(existing);
        var captor = ArgumentCaptor.forClass(RefreshToken.class);
        order.verify(refreshTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getTokenHash()).isEqualTo(TokenHashUtil.sha256Hex(rawOld));
        assertThat(captor.getValue().getRevoked()).isTrue();
    }

    @Test
    void refreshRevokesAllUserTokensOnReuseDetection() {
        AppUser user = AppUser.builder().userId(7L).email("u@nps.edu").role(Role.COE_ADMIN).isActive(true).build();
        String replayed = "replayed-token";
        RefreshToken revokedToken = RefreshToken.builder()
                .tokenId(11L)
                .user(user)
                .tokenHash(TokenHashUtil.sha256Hex(replayed))
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(true)
                .build();

        when(refreshTokenRepository.findByTokenHash(TokenHashUtil.sha256Hex(replayed)))
                .thenReturn(Optional.of(revokedToken));

        assertThatThrownBy(() -> authService.refresh(replayed))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Refresh token has been revoked");

        verify(refreshTokenRepository).revokeAllActiveByUserId(7L);
    }

    @Test
    void logoutRevokesExistingToken() {
        AppUser user = AppUser.builder().userId(1L).build();
        String raw = "active-token";
        RefreshToken active = RefreshToken.builder()
                .tokenId(12L)
                .user(user)
                .tokenHash(TokenHashUtil.sha256Hex(raw))
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenHash(TokenHashUtil.sha256Hex(raw)))
                .thenReturn(Optional.of(active));

        authService.logout(raw, null, null);

        assertThat(active.getRevoked()).isTrue();
        verify(refreshTokenRepository).save(active);
    }

    @Test
    void getCurrentUserReturnsSummary() {
        AppUser user = AppUser.builder()
                .userId(2L)
                .name("Anita Joshi")
                .email("anita@pccoe.edu")
                .role(Role.COE_ADMIN)
                .coeId(104L)
                .isActive(true)
                .build();

        when(appUserRepository.findById(2L)).thenReturn(Optional.of(user));

        UserSummaryResponse summary = authService.getCurrentUser(2L);

        assertThat(summary.getUserId()).isEqualTo(2L);
        assertThat(summary.getRole()).isEqualTo(Role.COE_ADMIN);
        assertThat(summary.getCoeId()).isEqualTo(104L);
    }

    @Test
    void forgotPasswordCreatesSingleUseTokenAndSendsEmail() {
        AppUser user = AppUser.builder()
                .userId(2L)
                .name("Anita Joshi")
                .email("anita@pccoe.edu")
                .role(Role.COE_ADMIN)
                .isActive(true)
                .build();

        when(appUserRepository.findByEmailIgnoreCase("anita@pccoe.edu")).thenReturn(Optional.of(user));

        authService.forgotPassword(new ForgotPasswordRequest("  Anita@pccoe.edu "));

        verify(passwordResetTokenRepository).markAllUnusedAsUsedByUserId(2L);
        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(passwordResetTokenRepository).save(tokenCaptor.capture());
        assertThat(tokenCaptor.getValue().getUsed()).isFalse();
        assertThat(tokenCaptor.getValue().getExpiresAt()).isAfter(Instant.now().plusSeconds(25 * 60));

        verify(emailService).sendPasswordResetEmail(
                org.mockito.ArgumentMatchers.eq("anita@pccoe.edu"),
                org.mockito.ArgumentMatchers.eq("Anita Joshi"),
                org.mockito.ArgumentMatchers.contains("/reset-password?token=")
        );
    }

    @Test
    void forgotPasswordSilentlyIgnoresUnknownEmail() {
        when(appUserRepository.findByEmailIgnoreCase("missing@nps.edu")).thenReturn(Optional.empty());

        authService.forgotPassword(new ForgotPasswordRequest("missing@nps.edu"));

        verify(passwordResetTokenRepository, never()).save(any());
        verify(emailService, never()).sendPasswordResetEmail(any(), any(), any());
    }

    @Test
    void resetPasswordUpdatesPasswordMarksTokenUsedAndRevokesRefreshTokens() {
        AppUser user = AppUser.builder()
                .userId(2L)
                .email("anita@pccoe.edu")
                .passwordHash(passwordEncoder.encode("OldPass#123"))
                .role(Role.COE_ADMIN)
                .isActive(true)
                .build();

        String rawToken = "valid-reset-token";
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .resetId(1L)
                .user(user)
                .tokenHash(TokenHashUtil.sha256Hex(rawToken))
                .expiresAt(Instant.now().plusSeconds(900))
                .used(false)
                .build();

        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256Hex(rawToken)))
                .thenReturn(Optional.of(resetToken));
        when(passwordResetTokenRepository.markUsedIfUnused(1L)).thenReturn(1);

        authService.resetPassword(new ResetPasswordRequest(rawToken, "NewPass#123"));

        assertThat(passwordEncoder.matches("NewPass#123", user.getPasswordHash())).isTrue();
        verify(appUserRepository).save(user);
        verify(passwordResetTokenRepository).markUsedIfUnused(1L);
        verify(refreshTokenRepository).revokeAllActiveByUserId(2L);
    }

    @Test
    void resetPasswordRejectsUsedToken() {
        String rawToken = "used-reset-token";
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .resetId(2L)
                .user(AppUser.builder().userId(2L).isActive(true).build())
                .tokenHash(TokenHashUtil.sha256Hex(rawToken))
                .expiresAt(Instant.now().plusSeconds(900))
                .used(true)
                .build();

        when(passwordResetTokenRepository.findByTokenHash(TokenHashUtil.sha256Hex(rawToken)))
                .thenReturn(Optional.of(resetToken));

        assertThatThrownBy(() -> authService.resetPassword(new ResetPasswordRequest(rawToken, "NewPass#123")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already been used");

        verify(appUserRepository, never()).save(any());
    }

    @Test
    void twoLoginsRotateAndLogoutIndependently() {
        var user = AppUser.builder().userId(8L).email("user@test.org").isActive(true)
                .passwordHash(passwordEncoder.encode("TestOnly123")).role(Role.SURVEY_ADMIN).build();
        when(appUserRepository.findForLogin(user.getEmail())).thenReturn(Optional.of(user));
        var rows = new java.util.ArrayList<RefreshToken>();
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> {
            RefreshToken row = inv.getArgument(0);
            row.setTokenId(rows.size() + 1L);
            rows.add(row);
            return row;
        });
        when(refreshTokenRepository.findByTokenHash(any())).thenAnswer(inv -> rows.stream()
                .filter(r -> r.getTokenHash().equals(inv.getArgument(0))).findFirst());
        var credentials = new LoginRequest(user.getEmail(), "TestOnly123");
        var first = authService.login(credentials, "127.0.0.1");
        var second = authService.login(credentials, "127.0.0.2");
        var rotated = authService.refresh(first.refreshToken());
        assertThat(rows).hasSize(3);
        assertThat(rows.get(2).getRevoked()).isTrue();
        var claims = jwtService.parseClaims(first.response().getAccessToken());
        Long id = claims.get("tokenId", Long.class);
        assertThat(id).isEqualTo(1L);
        assertThat(jwtService.parseClaims(rotated.response().getAccessToken()).get("tokenId", Long.class)).isEqualTo(id);
        assertThat(jwtService.parseClaims(second.response().getAccessToken()).get("tokenId", Long.class)).isEqualTo(2L);
        authService.logout(rotated.refreshToken(), id, user.getUserId());
        verify(refreshTokenRepository).revokeLogin(1L, 8L);
        verify(refreshTokenRepository, never()).revokeLogin(2L, 8L);
        verify(refreshTokenRepository, never()).revokeAllActiveByUserId(8L);
    }
}
