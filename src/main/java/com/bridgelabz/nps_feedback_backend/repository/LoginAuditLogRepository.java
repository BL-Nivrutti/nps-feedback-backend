package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.LoginAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public interface LoginAuditLogRepository extends JpaRepository<LoginAuditLog, Long> {

    @Query("""
            SELECT COUNT(l) FROM LoginAuditLog l
            WHERE l.email = :email
              AND l.success = false
              AND (l.failureReason IS NULL OR l.failureReason <> :excludedReason)
              AND l.attemptedAt >= :since
            """)
    long countRecentFailuresByEmail(
            @Param("email") String email,
            @Param("excludedReason") String excludedReason,
            @Param("since") Instant since);

    @Query("""
            SELECT COUNT(l) FROM LoginAuditLog l
            WHERE l.ipAddress = :ipAddress
              AND l.success = false
              AND (l.failureReason IS NULL OR l.failureReason <> :excludedReason)
              AND l.attemptedAt >= :since
            """)
    long countRecentFailuresByIpAddress(
            @Param("ipAddress") String ipAddress,
            @Param("excludedReason") String excludedReason,
            @Param("since") Instant since);
}
