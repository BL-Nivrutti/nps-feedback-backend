package com.bridgelabz.nps_feedback_backend.constant;

public final class AuthConstants {

    private AuthConstants() {
    }

    public static final String REFRESH_TOKEN_COOKIE_NAME = "refresh_token";
    public static final String REFRESH_COOKIE_PATH = "/auth";
    public static final String TOKEN_TYPE_BEARER = "Bearer";
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String INVALID_CREDENTIALS_MSG = "Invalid email or password";
    public static final int MAX_FAILED_LOGIN_ATTEMPTS = 5;
    public static final long LOGIN_LOCKOUT_WINDOW_MINUTES = 15L;
    public static final String FAILURE_REASON_INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String FAILURE_REASON_ACCOUNT_INACTIVE = "ACCOUNT_INACTIVE";
    public static final String FAILURE_REASON_RATE_LIMITED = "RATE_LIMITED";
    public static final String TOO_MANY_LOGIN_ATTEMPTS_MSG =
            "Too many failed login attempts. Please try again after 15 minutes.";
    public static final long PASSWORD_RESET_EXPIRY_MINUTES = 30L;
}
