package com.bridgelabz.nps_feedback_backend.controller;

import com.bridgelabz.nps_feedback_backend.config.JwtProperties;
import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginResponse;
import com.bridgelabz.nps_feedback_backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Admin login and session endpoints")
public class AuthController {

    private final AuthService authService;
    private final JwtProperties jwtProperties;

    @PostMapping("/login")
    @Operation(summary = "Admin login", description = "Authenticates SUPER_ADMIN or COE_ADMIN and returns a short-lived JWT access token plus an HttpOnly refresh token cookie.")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request);

        ResponseCookie refreshCookie = ResponseCookie.from(AuthConstants.REFRESH_TOKEN_COOKIE_NAME, result.refreshToken())
                .httpOnly(true)
                .secure(jwtProperties.isCookieSecure())
                .sameSite(jwtProperties.getCookieSameSite())
                .path(AuthConstants.REFRESH_COOKIE_PATH)
                .maxAge(Duration.ofMillis(jwtProperties.getRefreshTokenExpirationMs()))
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
                .body(result.response());
    }
}
