package com.bridgelabz.nps_feedback_backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.jwt")
@Getter
@Setter
public class JwtProperties {

    private String secret;
    private long accessTokenExpirationMs = 900_000L;
    private long refreshTokenExpirationMs = 604_800_000L;
    private boolean cookieSecure = true;
    private String cookieSameSite = "Lax";
}
