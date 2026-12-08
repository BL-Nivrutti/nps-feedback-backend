package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginResponse;
import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;
import com.bridgelabz.nps_feedback_backend.entity.AppUser;
import com.bridgelabz.nps_feedback_backend.entity.RefreshToken;
import com.bridgelabz.nps_feedback_backend.exception.InvalidCredentialsException;
import com.bridgelabz.nps_feedback_backend.exception.TooManyRequestsException;
import com.bridgelabz.nps_feedback_backend.mapper.AuthMapper;
import com.bridgelabz.nps_feedback_backend.repository.AppUserRepository;
import com.bridgelabz.nps_feedback_backend.repository.RefreshTokenRepository;
import com.bridgelabz.nps_feedback_backend.security.JwtService;
import com.bridgelabz.nps_feedback_backend.service.AuthService;
import com.bridgelabz.nps_feedback_backend.service.LoginAuditService;
import com.bridgelabz.nps_feedback_backend.util.TokenHashUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;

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

    @Override
    @Transactional
    public LoginResult login(LoginRequest request, String clientIp) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (loginAuditService.isRateLimited(normalizedEmail, clientIp)) {
            loginAuditService.recordFailure(normalizedEmail, clientIp, AuthConstants.FAILURE_REASON_RATE_LIMITED);
            log.warn("Login rate-limited for email={} ip={}", normalizedEmail, clientIp);
            throw new TooManyRequestsException(AuthConstants.TOO_MANY_LOGIN_ATTEMPTS_MSG);
        }

        AppUser user = appUserRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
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

        LoginResult result = issueTokens(user);
        loginAuditService.recordSuccess(normalizedEmail, clientIp);
        log.info("Login succeeded for userId={} role={}", user.getUserId(), user.getRole());
        return result;
    }

    @Override
    @Transactional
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

        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        LoginResult result = issueTokens(user);
        log.debug("Rotated refresh token for userId={}", user.getUserId());
        return result;
    }

    @Override
    @Transactional
    public void logout(String rawRefreshToken) {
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

    private LoginResult issueTokens(AppUser user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = TokenHashUtil.generateOpaqueToken();

        RefreshToken refreshTokenEntity = RefreshToken.builder()
                .user(user)
                .tokenHash(TokenHashUtil.sha256Hex(rawRefreshToken))
                .expiresAt(Instant.now().plusMillis(jwtProperties.getRefreshTokenExpirationMs()))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshTokenEntity);

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType(AuthConstants.TOKEN_TYPE_BEARER)
                .expiresIn(jwtProperties.getAccessTokenExpirationMs() / 1000)
                .user(authMapper.toUserSummary(user))
                .build();

        return new LoginResult(response, rawRefreshToken);
    }
}
