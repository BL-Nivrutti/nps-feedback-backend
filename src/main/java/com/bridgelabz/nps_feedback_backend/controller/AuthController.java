package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.dto.CommonDto;
import com.bridgelabz.nps_feedback_backend.dto.ForgotPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginResponse;
import com.bridgelabz.nps_feedback_backend.dto.MessageResponse;
import com.bridgelabz.nps_feedback_backend.dto.ResetPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;
import com.bridgelabz.nps_feedback_backend.security.CustomUserDetails;
import com.bridgelabz.nps_feedback_backend.security.JwtAuthenticationFilter;
import com.bridgelabz.nps_feedback_backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Admin login, token refresh, logout, and profile endpoints")
public class AuthController {

    private final AuthService authService;
    private final JwtProperties jwtProperties;

    @PostMapping("/login")
    @Operation(summary = "Admin login", description = "Authenticates SUPER_ADMIN, SURVEY_ADMIN, or COE_ADMIN and returns a short-lived JWT access token plus an HttpOnly refresh token cookie.")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        String clientIp = extractClientIp(httpRequest);
        AuthService.LoginResult result = authService.login(request, clientIp);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(result.refreshToken(), jwtProperties.getRefreshTokenExpirationMs()).toString())
                .body(result.response());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token", description = "Validates the HttpOnly refresh_token cookie, rotates it, and returns a new JWT access token.")
    public ResponseEntity<LoginResponse> refresh(
            @CookieValue(name = AuthConstants.REFRESH_TOKEN_COOKIE_NAME, required = false) String refreshToken) {
        AuthService.LoginResult result = authService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie(result.refreshToken(), jwtProperties.getRefreshTokenExpirationMs()).toString())
                .body(result.response());
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout admin", description = "Revokes access and refresh tokens for this login and clears the HttpOnly cookie.")
    public ResponseEntity<MessageResponse> logout(
            HttpServletRequest request, @AuthenticationPrincipal CustomUserDetails principal,
            @CookieValue(name = AuthConstants.REFRESH_TOKEN_COOKIE_NAME, required = false) String refreshToken) {
        authService.logout(refreshToken, (Long) request.getAttribute(JwtAuthenticationFilter.LOGIN_ID),
                principal == null ? null : principal.getUserId());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, buildRefreshCookie("", 0L).toString())
                .body(new MessageResponse("Logged out successfully"));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current admin profile", description = "Returns the authenticated admin's name, role, and CoE details.")
    public ResponseEntity<UserSummaryResponse> me(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(authService.getCurrentUser(principal.getUserId()));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request password reset", description = "Sends a single-use password reset link (30 min expiry) if an active account exists.")
    public ResponseEntity<CommonDto<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return ResponseEntity.ok(CommonDto.success(
                "If an active account exists for this email, a password reset link has been sent."));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password", description = "Validates the one-time reset token, updates the password, and revokes active sessions.")
    public ResponseEntity<CommonDto<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(CommonDto.success("Password has been reset successfully"));
    }

    private ResponseCookie buildRefreshCookie(String value, long maxAgeMs) {
        return ResponseCookie.from(AuthConstants.REFRESH_TOKEN_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(jwtProperties.isCookieSecure())
                .sameSite(jwtProperties.getCookieSameSite())
                .path(AuthConstants.REFRESH_COOKIE_PATH)
                .maxAge(Duration.ofMillis(maxAgeMs))
                .build();
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        String ip = StringUtils.hasText(forwardedFor)
                ? forwardedFor.split(",")[0].trim()
                : request.getRemoteAddr();
        if (!StringUtils.hasText(ip)) {
            return null;
        }
        return ip.length() > 45 ? ip.substring(0, 45) : ip;
    }
}
