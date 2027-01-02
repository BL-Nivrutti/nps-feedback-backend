package com.bridgelabz.nps_feedback_backend.service;

import com.bridgelabz.nps_feedback_backend.dto.ForgotPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginRequest;
import com.bridgelabz.nps_feedback_backend.dto.LoginResponse;
import com.bridgelabz.nps_feedback_backend.dto.ResetPasswordRequest;
import com.bridgelabz.nps_feedback_backend.dto.UserSummaryResponse;

public interface AuthService {

    record LoginResult(LoginResponse response, String refreshToken) {
    }

    LoginResult login(LoginRequest request, String clientIp);

    LoginResult refresh(String rawRefreshToken);

    void logout(String rawRefreshToken, Long tokenId, Long userId);

    UserSummaryResponse getCurrentUser(Long userId);

    void forgotPassword(ForgotPasswordRequest request);

    void resetPassword(ResetPasswordRequest request);
}
