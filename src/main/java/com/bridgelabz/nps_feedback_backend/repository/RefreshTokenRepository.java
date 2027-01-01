package com.bridgelabz.nps_feedback_backend.repository;

import com.bridgelabz.nps_feedback_backend.entity.RefreshToken;
import com.bridgelabz.nps_feedback_backend.enums.Role;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    // TiDB requires plain FOR UPDATE here. Hibernate adds an unsupported OF alias.
    @Query(value = """
            SELECT r.* FROM refresh_token r
            JOIN app_user u ON u.user_id = r.user_id
            WHERE r.token_hash = :hash FOR UPDATE
            """, nativeQuery = true)
    Optional<RefreshToken> findByTokenHash(@Param("hash") String tokenHash);

    @Query("""
            select count(r) from RefreshToken r join r.user u
            where r.tokenId = :id and r.revoked = false and r.expiresAt > :now
              and u.userId = :uid and u.isActive = true and u.role = :role
              and (u.coeId = :coe or (u.coeId is null and :coe is null))
            """)
    long countActiveLogin(@Param("id") Long tokenId, @Param("uid") Long userId,
            @Param("role") Role role, @Param("coe") Long coeId, @Param("now") Instant now);

    @Modifying
    @Query("update RefreshToken r set r.revoked = true where r.tokenId = :id and r.user.userId = :uid")
    int revokeLogin(@Param("id") Long tokenId, @Param("uid") Long userId);

    @Modifying
    @Query("UPDATE RefreshToken rt SET rt.revoked = true WHERE rt.user.userId = :userId AND rt.revoked = false")
    int revokeAllActiveByUserId(@Param("userId") Long userId);
}
