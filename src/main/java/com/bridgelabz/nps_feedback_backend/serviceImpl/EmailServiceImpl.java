package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.config.MailProperties;
import com.bridgelabz.nps_feedback_backend.service.EmailService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailServiceImpl implements EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final MailProperties mailProperties;

    public EmailServiceImpl(ObjectProvider<JavaMailSender> mailSenderProvider, MailProperties mailProperties) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailProperties = mailProperties;
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String name, String resetLink) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (!mailProperties.isEnabled() || mailSender == null) {
            // In local development without SMTP, log the reset link so developers/testers can verify the flow
            log.info("[DEV MAIL DISABLED] Password reset link for {} ({}): {}", name, toEmail, resetLink);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailProperties.getFrom());
        message.setTo(toEmail);
        message.setSubject("NPS Portal - Password Reset Request");
        message.setText("""
                Hi %s,

                We received a request to reset your NPS Portal password.
                Use the link below to set a new password (valid for 30 minutes, single use):

                %s

                If you did not request this, you can safely ignore this email.
                """.formatted(name, resetLink));

        mailSender.send(message);
        log.info("Sent password reset email to {}", toEmail);
    }
}
