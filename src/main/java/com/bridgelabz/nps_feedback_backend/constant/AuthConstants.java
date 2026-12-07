package com.bridgelabz.nps_feedback_backend.constant;

public final class AuthConstants {

    private AuthConstants() {
    }

    public static final String REFRESH_TOKEN_COOKIE_NAME = "refresh_token";
    public static final String REFRESH_COOKIE_PATH = "/auth";
    public static final String TOKEN_TYPE_BEARER = "Bearer";
    public static final String BEARER_PREFIX = "Bearer ";
    public static final String INVALID_CREDENTIALS_MSG = "Invalid email or password";
}
