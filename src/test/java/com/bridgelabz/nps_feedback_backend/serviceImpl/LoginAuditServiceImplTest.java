package com.bridgelabz.nps_feedback_backend.serviceImpl;

import com.bridgelabz.nps_feedback_backend.constant.AuthConstants;
import com.bridgelabz.nps_feedback_backend.entity.LoginAuditLog;
import com.bridgelabz.nps_feedback_backend.repository.LoginAuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAuditServiceImplTest {

    @Mock
    private LoginAuditLogRepository loginAuditLogRepository;

    @InjectMocks
    private LoginAuditServiceImpl loginAuditService;

    @Test
    void isRateLimitedReturnsTrueWhenEmailFailuresReachThreshold() {
        when(loginAuditLogRepository.countRecentFailuresByEmail(
                eq("user@nps.edu"),
                eq(AuthConstants.FAILURE_REASON_RATE_LIMITED),
                any(Instant.class)))
                .thenReturn(5L);

        boolean limited = loginAuditService.isRateLimited("user@nps.edu", "10.0.0.1");

        assertThat(limited).isTrue();
        verify(loginAuditLogRepository, never()).countRecentFailuresByIpAddress(any(), any(), any());
    }

    @Test
    void isRateLimitedReturnsTrueWhenIpFailuresReachThreshold() {
        when(loginAuditLogRepository.countRecentFailuresByEmail(
                eq("user@nps.edu"),
                eq(AuthConstants.FAILURE_REASON_RATE_LIMITED),
                any(Instant.class)))
                .thenReturn(2L);
        when(loginAuditLogRepository.countRecentFailuresByIpAddress(
                eq("10.0.0.1"),
                eq(AuthConstants.FAILURE_REASON_RATE_LIMITED),
                any(Instant.class)))
                .thenReturn(5L);

        boolean limited = loginAuditService.isRateLimited("user@nps.edu", "10.0.0.1");

        assertThat(limited).isTrue();
    }

    @Test
    void isRateLimitedReturnsFalseWhenBelowThreshold() {
        when(loginAuditLogRepository.countRecentFailuresByEmail(
                eq("user@nps.edu"),
                eq(AuthConstants.FAILURE_REASON_RATE_LIMITED),
                any(Instant.class)))
                .thenReturn(4L);
        when(loginAuditLogRepository.countRecentFailuresByIpAddress(
                eq("10.0.0.1"),
                eq(AuthConstants.FAILURE_REASON_RATE_LIMITED),
                any(Instant.class)))
                .thenReturn(4L);

        boolean limited = loginAuditService.isRateLimited("user@nps.edu", "10.0.0.1");

        assertThat(limited).isFalse();
    }

    @Test
    void recordSuccessAndFailurePersistAuditEntries() {
        loginAuditService.recordSuccess("user@nps.edu", "127.0.0.1");
        loginAuditService.recordFailure("user@nps.edu", "127.0.0.1", AuthConstants.FAILURE_REASON_INVALID_CREDENTIALS);

        ArgumentCaptor<LoginAuditLog> captor = ArgumentCaptor.forClass(LoginAuditLog.class);
        verify(loginAuditLogRepository, org.mockito.Mockito.times(2)).save(captor.capture());

        LoginAuditLog successLog = captor.getAllValues().get(0);
        assertThat(successLog.getSuccess()).isTrue();
        assertThat(successLog.getFailureReason()).isNull();
        assertThat(successLog.getEmail()).isEqualTo("user@nps.edu");

        LoginAuditLog failureLog = captor.getAllValues().get(1);
        assertThat(failureLog.getSuccess()).isFalse();
        assertThat(failureLog.getFailureReason()).isEqualTo(AuthConstants.FAILURE_REASON_INVALID_CREDENTIALS);
    }
}
