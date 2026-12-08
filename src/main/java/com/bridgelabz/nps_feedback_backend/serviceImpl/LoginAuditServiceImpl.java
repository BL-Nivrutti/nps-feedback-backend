package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.entity.LoginAuditLog;
import com.bridgelabz.nps_feedback_backend.repository.LoginAuditLogRepository;
import com.bridgelabz.nps_feedback_backend.service.LoginAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class LoginAuditServiceImpl implements LoginAuditService {

    private final LoginAuditLogRepository loginAuditLogRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean isRateLimited(String normalizedEmail, String ipAddress) {
        Instant windowStart = Instant.now().minus(AuthConstants.LOGIN_LOCKOUT_WINDOW_MINUTES, ChronoUnit.MINUTES);

        long emailFailures = loginAuditLogRepository.countRecentFailuresByEmail(
                normalizedEmail,
                AuthConstants.FAILURE_REASON_RATE_LIMITED,
                windowStart);
        if (emailFailures >= AuthConstants.MAX_FAILED_LOGIN_ATTEMPTS) {
            return true;
        }

        if (StringUtils.hasText(ipAddress)) {
            long ipFailures = loginAuditLogRepository.countRecentFailuresByIpAddress(
                    ipAddress,
                    AuthConstants.FAILURE_REASON_RATE_LIMITED,
                    windowStart);
            return ipFailures >= AuthConstants.MAX_FAILED_LOGIN_ATTEMPTS;
        }
        return false;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(String normalizedEmail, String ipAddress) {
        saveLog(normalizedEmail, ipAddress, true, null);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String normalizedEmail, String ipAddress, String failureReason) {
        saveLog(normalizedEmail, ipAddress, false, failureReason);
    }

    private void saveLog(String normalizedEmail, String ipAddress, boolean success, String failureReason) {
        LoginAuditLog entry = LoginAuditLog.builder()
                .email(normalizedEmail)
                .ipAddress(ipAddress)
                .success(success)
                .failureReason(failureReason)
                .build();
        loginAuditLogRepository.save(entry);
    }
}
