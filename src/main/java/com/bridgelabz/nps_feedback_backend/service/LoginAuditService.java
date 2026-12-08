package com.bridgelabz.nps_feedback_backend.service;

public interface LoginAuditService {

    boolean isRateLimited(String normalizedEmail, String ipAddress);

    void recordSuccess(String normalizedEmail, String ipAddress);

    void recordFailure(String normalizedEmail, String ipAddress, String failureReason);
}
