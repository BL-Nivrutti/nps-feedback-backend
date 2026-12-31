package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.config.MailProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class EmailServiceImplTest {
    @Test
    void noResetSecretsInLogsWhenMailIsUnavailable(CapturedOutput output) {
        var provider = new DefaultListableBeanFactory().getBeanProvider(JavaMailSender.class);
        new EmailServiceImpl(provider, new MailProperties()).sendPasswordResetEmail(
                "test@example.org", "User", "https://example.org/reset-password?token=secret-marker");
        assertThat(output.getAll()).doesNotContain("secret-marker", "/reset-password");
    }
}
