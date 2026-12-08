package com.bridgelabz.nps_feedback_backend.service;

public interface EmailService {

    void sendPasswordResetEmail(String toEmail, String name, String resetLink);
}
