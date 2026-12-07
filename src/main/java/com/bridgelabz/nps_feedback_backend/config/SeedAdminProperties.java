package com.bridgelabz.nps_feedback_backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.seed.admin")
@Getter
@Setter
public class SeedAdminProperties {

    private boolean enabled = false;
    private String name;
    private String email;
    private String password;
}
