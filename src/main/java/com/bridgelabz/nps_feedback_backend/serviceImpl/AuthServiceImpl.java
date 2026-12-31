package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.dto.ForgotPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginResponse;
import com.bridgelabz.nps_feedback_backend.dto.ResetPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.PasswordResetToken;
import com.bridgelabz.nps_feedback_backend.entity.RefreshToken;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final AppUserRepository appUserRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final AuthMapper authMapper;
    private final LoginAuditService loginAuditService;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailService emailService;

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl = "http://localhost:5173";

    @Override
    @Transactional
    public LoginResult login(LoginRequest request, String clientIp) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (loginAuditService.isRateLimited(normalizedEmail, clientIp)) {
            loginAuditService.recordFailure(normalizedEmail, clientIp, AuthConstants.FAILURE_REASON_RATE_LIMITED);
            log.warn("Login rate-limited for email={} ip={}", normalizedEmail, clientIp);
            throw new TooManyRequestsException(AuthConstants.TOO_MANY_LOGIN_ATTEMPTS_MSG);
        }

        AppUser user = appUserRepository.findForLogin(normalizedEmail).orElse(null);
        if (user == null) {
            loginAuditService.recordFailure(normalizedEmail, clientIp, AuthConstants.FAILURE_REASON_INVALID_CREDENTIALS);
            log.debug("Login failed: unknown email={}", normalizedEmail);
            throw new InvalidCredentialsException(AuthConstants.INVALID_CREDENTIALS_MSG);
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            loginAuditService.recordFailure(normalizedEmail, clientIp, AuthConstants.FAILURE_REASON_ACCOUNT_INACTIVE);
            log.debug("Login failed: inactive userId={}", user.getUserId());
            throw new InvalidCredentialsException(AuthConstants.INVALID_CREDENTIALS_MSG);
        }

        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            loginAuditService.recordFailure(normalizedEmail, clientIp, AuthConstants.FAILURE_REASON_INVALID_CREDENTIALS);
            log.debug("Login failed: invalid password for userId={}", user.getUserId());
            throw new InvalidCredentialsException(AuthConstants.INVALID_CREDENTIALS_MSG);
        }

        LoginResult result = issueTokens(user, null);
        loginAuditService.recordSuccess(normalizedEmail, clientIp);
        log.info("Login succeeded for userId={} role={}", user.getUserId(), user.getRole());
        return result;
    }

    @Override
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public LoginResult refresh(String rawRefreshToken) {
        if (!StringUtils.hasText(rawRefreshToken)) {
            throw new InvalidCredentialsException("Invalid or missing refresh token");
        }

        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        RefreshToken storedToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid or expired refresh token"));

        if (Boolean.TRUE.equals(storedToken.getRevoked())) {
            // Reuse of a revoked token indicates possible theft — revoke all active sessions for this user
            Long userId = storedToken.getUser().getUserId();
            refreshTokenRepository.revokeAllActiveByUserId(userId);
            log.warn("Refresh token reuse detected; revoked all active tokens for userId={}", userId);
            throw new InvalidCredentialsException("Refresh token has been revoked");
        }

        if (storedToken.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidCredentialsException("Refresh token has expired");
        }

        AppUser user = storedToken.getUser();
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InvalidCredentialsException(AuthConstants.INVALID_CREDENTIALS_MSG);
        }

        LoginResult result = issueTokens(user, storedToken);
        log.debug("Rotated refresh token for userId={}", user.getUserId());
        return result;
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken, Long tokenId, Long userId) {
        if (tokenId != null && userId != null) {
            refreshTokenRepository.revokeLogin(tokenId, userId);
            return;
        }
        if (!StringUtils.hasText(rawRefreshToken)) {
            return;
        }
        String tokenHash = TokenHashUtil.sha256Hex(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(token -> {
            if (!Boolean.TRUE.equals(token.getRevoked())) {
                token.setRevoked(true);
                refreshTokenRepository.save(token);
                log.debug("Revoked refresh token for userId={}", token.getUser().getUserId());
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public UserSummaryResponse getCurrentUser(Long userId) {
        AppUser user = appUserRepository.findById(userId)
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new InvalidCredentialsException("Account is inactive");
        }
        return authMapper.toUserSummary(user);
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        AppUser user = appUserRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);

        if (user == null || !Boolean.TRUE.equals(user.getIsActive())) {
            log.debug("Password reset requested for unknown or inactive email={}", normalizedEmail);
            return;
        }

        passwordResetTokenRepository.markAllUnusedAsUsedByUserId(user.getUserId());

        String rawToken = TokenHashUtil.generateOpaqueToken();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256Hex(rawToken))
                .expiresAt(Instant.now().plus(AuthConstants.PASSWORD_RESET_EXPIRY_MINUTES, ChronoUnit.MINUTES))
                .used(false)
                .build();
        passwordResetTokenRepository.save(resetToken);

        String resetLink = frontendBaseUrl + "/reset-password?token=" + rawToken;
        emailService.sendPasswordResetEmail(user.getEmail(), user.getName(), resetLink);
        log.info("Issued password reset token for userId={}", user.getUserId());
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = TokenHashUtil.sha256Hex(request.getToken().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token"));

        if (Boolean.TRUE.equals(resetToken.getUsed())) {
            throw new BadRequestException("Password reset token has already been used");
        }
        if (resetToken.getExpiresAt().isBefore(Instant.now())) {
            throw new BadRequestException("Password reset token has expired");
        }

        AppUser user = resetToken.getUser();
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BadRequestException("Account is inactive");
        }

        int updatedRows = passwordResetTokenRepository.markUsedIfUnused(resetToken.getResetId());
        if (updatedRows == 0) {
            throw new BadRequestException("Password reset token has already been used");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        appUserRepository.save(user);

        refreshTokenRepository.revokeAllActiveByUserId(user.getUserId());
        log.info("Password reset completed for userId={}", user.getUserId());
    }

    private LoginResult issueTokens(AppUser user, RefreshToken current) {
        String rawRefreshToken = TokenHashUtil.generateOpaqueToken();
        String hash = TokenHashUtil.sha256Hex(rawRefreshToken);
        Instant expires = Instant.now().plusMillis(jwtProperties.getRefreshTokenExpirationMs());
        if (current == null) {
            current = refreshTokenRepository.save(RefreshToken.builder()
                    .user(user).tokenHash(hash).expiresAt(expires).build());
        } else {
            // Keep the login's primary key stable across tabs. Preserve the old hash for replay detection.
            RefreshToken retired = RefreshToken.builder()
                    .user(user).tokenHash(current.getTokenHash()).expiresAt(current.getExpiresAt())
                    .revoked(true).build();
            current.setTokenHash(hash);
            current.setExpiresAt(expires);
            // Release the unique hash before inserting its revoked copy in this transaction.
            refreshTokenRepository.saveAndFlush(current);
            refreshTokenRepository.save(retired);
        }
        String accessToken = jwtService.generateAccessToken(user, current.getTokenId());

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType(AuthConstants.TOKEN_TYPE_BEARER)
                .expiresIn(jwtProperties.getAccessTokenExpirationMs() / 1000)
                .user(authMapper.toUserSummary(user))
                .build();

        return new LoginResult(response, rawRefreshToken);
    }
}
